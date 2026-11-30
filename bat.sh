#!/bin/bash
cd /workspaces/sever/mc/bungee && screen -dmS bungee java -Xmx512M -jar bungee.jar && sleep 4
cd /workspaces/sever/mc && screen -dmS paper /usr/lib/jvm/java-21-openjdk-amd64/bin/java -Xmx4G -jar server.jar nogui && sleep 15
screen -dmS pe_link bash -c "while true; do ssh -p 443 -o StrictHostKeyChecking=no -o ServerAliveInterval=30 -R0:localhost:19132 udp@a.pinggy.io > /tmp/pe.log 2>&1; sleep 2; done"
sleep 6
sed -i 's/auth-type: online/auth-type: floodgate/g' /workspaces/sever/mc/plugins/Geyser-Spigot/config.yml 2>/dev/null
PE_URL=$(grep -oE '[a-z0-9-]+\.run\.pinggy-free\.link:[0-9]+' /tmp/pe.log | head -n 1)


pkill -f ngrok 2>/dev/null; nohup ngrok http --url=angles-irk-richness.ngrok-free.dev 8081 >/tmp/ngrok.log 2>&1 &

echo "=== KET NOI MCPE (BEDROCK) ==="
MCPE_URL=$(grep -rhoE "[a-zA-Z0-9.-]+\.ply\.gg:[0-9]+|[0-9]+\.tcp\.[a-z0-9.-]+:[0-9]+" /tmp/*.log /workspaces/sever/*.log 2>/dev/null | tail -n 1)
if [ -n "$MCPE_URL" ]; then
    echo "IP MCPE: $(echo $MCPE_URL | cut -d: -f1)"
    echo "Port MCPE: $(echo $MCPE_URL | cut -d: -f2)"
else
    echo "IP MCPE: $CODESPACE_NAME-4040.app.github.dev (hoac kiem tra Playit/Geyser port 19132)"
    echo "Port MCPE: 4040"
fi

# Bat BungeeCord (Eaglercraft 8081) & Ngrok ben vung bang setsid
pkill -f bungee.jar 2>/dev/null
sleep 1
setsid java -Xms128M -Xmx512M -jar /workspaces/sever/mc/bungee/bungee.jar --nojline >/workspaces/sever/mc/bungee/bungee.log 2>&1 < /dev/null &
pkill -f ngrok 2>/dev/null
sleep 1
setsid ngrok http --domain=angles-irk-richness.ngrok-free.dev 8081 >/tmp/ngrok.log 2>&1 < /dev/null &
sleep 3
gh codespace ports forward 8081:8081 4040:4040 4040:4040 -c "$CODESPACE_NAME" >/dev/null 2>&1 &
sleep 1
gh codespace ports visibility 8081:public 4040:public -c "$CODESPACE_NAME" >/dev/null 2>&1 &
echo "=== EAGLERCRAFT: wss://angles-irk-richness.ngrok-free.dev ==="
