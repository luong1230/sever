#!/bin/bash
pkill -f bangchat_web.py 2>/dev/null
sleep 1
setsid python3 /workspaces/sever/bangchat_web.py >/tmp/web.log 2>&1 < /dev/null &
sleep 1
gh codespace ports forward 8085:8085 -c "$CODESPACE_NAME" >/dev/null 2>&1 &
sleep 2
gh codespace ports visibility 8085:public -c "$CODESPACE_NAME"
echo "=== DA BAT BANG CHAT & CONG KHAI CONG 8085 ==="
echo "https://$CODESPACE_NAME-8085.app.github.dev"
