#!/bin/bash
/workspaces/sever/tat.sh && /workspaces/sever/bat.sh



pkill -f bungee.jar 2>/dev/null; (cd /workspaces/sever/mc/bungee && nohup java -Xms128M -Xmx256M -jar bungee.jar >/dev/null 2>&1 &)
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
