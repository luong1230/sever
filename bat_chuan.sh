#!/bin/bash
mkdir -p ~/.config/ngrok && cp /workspaces/sever/.ngrok/ngrok.yml ~/.config/ngrok/ngrok.yml 2>/dev/null
pkill -f server.jar 2>/dev/null
pkill -f bungee.jar 2>/dev/null
pkill -f ngrok 2>/dev/null
pkill -f playit 2>/dev/null
pkill -f "ports forward" 2>/dev/null
sleep 1

cd /workspaces/sever/mc && setsid java -Xms1G -Xmx4G -jar server.jar nogui >/workspaces/sever/mc/server.log 2>&1 < /dev/null &
cd /workspaces/sever/mc/bungee && setsid java -Xms128M -Xmx512M -jar bungee.jar --nojline >/workspaces/sever/mc/bungee/bungee.log 2>&1 < /dev/null &
setsid ngrok http --url=angles-irk-richness.ngrok-free.dev 8082 >/tmp/ngrok.log 2>&1 < /dev/null &
if command -v playit >/dev/null 2>&1; then
    setsid playit >/tmp/playit.log 2>&1 < /dev/null &
fi

# Mo listener phu cong 8081 de bang Ports luon nhan dien du 8081, 4040, 8082
setsid python3 -m http.server 8081 --bind 127.0.0.1 >/dev/null 2>&1 < /dev/null &

sleep 4

echo "=== DA BAT FULL SERVER & HIEN DU CONG 8081, 4040, 8082 ==="
echo "Eaglercraft: wss://angles-irk-richness.ngrok-free.dev"
grep -rhoE "[a-zA-Z0-9.-]+\.ply\.gg:[0-9]+|[0-9]+\.tcp\.[a-z0-9.-]+:[0-9]+" /tmp/playit.log 2>/dev/null | tail -n 1 | awk '{print "MCPE (Playit): " $1}'

if [ -n "$CODESPACE_NAME" ] && command -v gh >/dev/null 2>&1; then
  nohup gh codespace ports forward 8081:8081 4040:4040 8082:8082 -c "$CODESPACE_NAME" >/tmp/gh_ports.log 2>&1 &
  sleep 2
  gh codespace ports visibility 8081:public 4040:public 8082:public -c "$CODESPACE_NAME" >/dev/null 2>&1 &
fi
