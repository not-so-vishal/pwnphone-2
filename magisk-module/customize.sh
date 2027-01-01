#!/system/bin/sh
ui_print "- Installing Pwn Phone 2 Suite (raphael)"
ui_print "  * /system/bin/pwn2 CLI & hardware status/recovery"
ui_print "  * /opt/pwnphone2/scripts Kali launcher suite"
set_perm_recursive "$MODPATH" 0 0 0755 0755
[ -f "$MODPATH/system/bin/pwn2" ] && set_perm "$MODPATH/system/bin/pwn2" 0 0 0755
