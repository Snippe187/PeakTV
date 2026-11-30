#!/system/bin/sh
L=/data/local/tmp/peaktv_daemon.log
mkdir -p /data/peaktv
chmod 755 /data/peaktv
setprop service.adb.tcp.port 5555
stop adbd
start adbd
sleep 15
# app_process auto-transitions to the zygote SELinux domain, which may not create TCP sockets -> try other domains
for CTX in u:r:shell:s0 u:r:init_shell:s0 u:r:su:s0 none; do
  echo "try $CTX $(date +%T)" >> $L
  if [ "$CTX" = none ]; then
    CLASSPATH=/system/priv-app/PeakTV.apk app_process /system/bin de.peaktv.launcher.InputDaemon 1920 1080 >> $L 2>&1
  else
    runcon $CTX /system/bin/sh -c 'CLASSPATH=/system/priv-app/PeakTV.apk exec app_process /system/bin de.peaktv.launcher.InputDaemon 1920 1080' >> $L 2>&1
  fi
  echo "exit=$? $CTX $(date +%T)" >> $L
  sleep 3
done
