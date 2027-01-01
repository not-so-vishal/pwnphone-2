#!/usr/bin/env python3
"""Run a command inside a real Linux PTY with fixed mobile-friendly winsize."""
import errno
import fcntl
import os
import pty
import select
import signal
import struct
import sys
import termios

if len(sys.argv) < 2:
    sys.stderr.write("usage: pty_run.py <cmd> [args...]\n")
    sys.exit(2)

ROWS = int(os.environ.get("PWN2_ROWS", "34"))
COLS = int(os.environ.get("PWN2_COLS", "58"))

try:
    master_fd, slave_fd = pty.openpty()
except OSError:
    os.execvp(sys.argv[1], sys.argv[1:])

fcntl.ioctl(slave_fd, termios.TIOCSWINSZ, struct.pack("HHHH", ROWS, COLS, 0, 0))

pid = os.fork()
if pid == 0:
    os.close(master_fd)
    os.setsid()
    fcntl.ioctl(slave_fd, termios.TIOCSCTTY, 0)
    os.dup2(slave_fd, 0)
    os.dup2(slave_fd, 1)
    os.dup2(slave_fd, 2)
    if slave_fd > 2:
        os.close(slave_fd)
    os.execvp(sys.argv[1], sys.argv[1:])

os.close(slave_fd)

def _forward_sig(signum, _frame):
    try:
        os.killpg(pid, signum)
    except OSError:
        pass

signal.signal(signal.SIGINT, _forward_sig)
signal.signal(signal.SIGTERM, _forward_sig)
signal.signal(signal.SIGHUP, _forward_sig)

stdin_fd = sys.stdin.fileno()
stdout_fd = sys.stdout.fileno()
watch_fds = [master_fd, stdin_fd]
stdin_open = True

while master_fd in watch_fds:
    try:
        rlist, _, _ = select.select(watch_fds, [], [], 0.25)
    except InterruptedError:
        continue
    if master_fd in rlist:
        try:
            data = os.read(master_fd, 4096)
        except OSError as e:
            if e.errno == errno.EIO:
                data = b""
            else:
                raise
        if not data:
            break
        while data:
            written = os.write(stdout_fd, data)
            data = data[written:]
    if stdin_open and stdin_fd in rlist:
        try:
            inp = os.read(stdin_fd, 1024)
        except OSError:
            inp = b""
        if not inp:
            stdin_open = False
            watch_fds.remove(stdin_fd)
        else:
            os.write(master_fd, inp)

os.close(master_fd)
_, status = os.waitpid(pid, 0)
if os.WIFEXITED(status):
    sys.exit(os.WEXITSTATUS(status))
if os.WIFSIGNALED(status):
    sys.exit(128 + os.WTERMSIG(status))
sys.exit(1)
