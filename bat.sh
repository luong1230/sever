#!/bin/bash
pkill -9 -f "bungee.jar|server.jar|ngrok|pinggy.io|java_link|pe_link" 2>/dev/null; rm -f /tmp/pe.log; sleep 2
cd /workspaces/sever/mc/bungee && screen -dmS bungee java -Xmx512M -jar bungee.jar && sleep 4
cd /workspaces/sever/mc && screen -dmS paper /usr/lib/jvm/java-21-openjdk-amd64/bin/java -Xmx4G -jar server.jar nogui && sleep 15
nohup ngrok http --url=angles-irk-richness.ngrok-free.dev 8081 >/dev/null 2>&1 &
screen -dmS pe_link bash -c "while true; do ssh -p 443 -o StrictHostKeyChecking=no -o ServerAliveInterval=30 -R0:localhost:19132 udp@a.pinggy.io > /tmp/pe.log 2>&1; sleep 2; done"
sleep 6
sed -i 's/auth-type: online/auth-type: floodgate/g' /workspaces/sever/mc/plugins/Geyser-Spigot/config.yml 2>/dev/null
PE_URL=$(grep -oE '[a-z0-9-]+\.run\.pinggy-free\.link:[0-9]+' /tmp/pe.log | head -n 1)
printf "\n=========================================================================================\n%-45s %s\n%-45s %s\n\n%46s\n=========================================================================================\n" "link eaglecraft" "link mcpe" "wss://angles-irk-richness.ngrok-free.dev" "$PE_URL" "CHILL MC"
