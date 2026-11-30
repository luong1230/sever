import http.server, socketserver, json, os
PORT, CHAT_LOG, CMD_FILE = 8085, "/tmp/mc_web_chat.log", "/tmp/mc_web_cmd.txt"
HTML = "<!DOCTYPE html><html><head><meta charset=utf-8><meta name=viewport content=width=device-width,initial-scale=1><title>CHILL MC CHAT</title><style>body{background:#0f172a;color:#fff;font-family:sans-serif;margin:0;display:flex;flex-direction:column;height:100vh}header{background:#1e293b;padding:12px;font-weight:bold;color:#fbbf24}#box{flex:1;overflow-y:auto;padding:12px;display:flex;flex-direction:column;gap:6px}.msg{background:#1e293b;padding:8px;border-radius:6px;border-left:3px solid #38bdf8}form{display:flex;padding:8px;background:#1e293b;gap:6px}input{flex:1;padding:10px;border-radius:6px;border:1px solid #475569;background:#0f172a;color:#fff}button{padding:10px 18px;border-radius:6px;border:none;background:#f59e0b;font-weight:bold}</style></head><body><header>⚡ CHILL MC - BẢNG CHAT (CỔNG 8085)</header><div id=box></div><form onsubmit=sendMsg(event)><input id=inp placeholder=\"Nhập tin nhắn hoặc lệnh (/give, /op, /gamemode)...\"><button>Gửi</button></form><script>let last=0;async function load(){let d=await(await fetch(\"/api/m\")).json();if(d.l.length!==last){last=d.l.length;let b=document.getElementById(\"box\");b.innerHTML=d.l.map(x=>\"<div class=msg>\"+x+\"</div>\").join(\"\");b.scrollTop=b.scrollHeight}}async function sendMsg(e){e.preventDefault();let i=document.getElementById(\"inp\"),v=i.value.trim();if(!v)return;i.value=\"\";await fetch(\"/api/s\",{method:\"POST\",body:JSON.stringify({t:v})});load()}setInterval(load,1000);load()</script></body></html>"
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path=="/api/m":
            l=open(CHAT_LOG,encoding="utf-8").read().splitlines()[-100:] if os.path.exists(CHAT_LOG) else ["[Hệ thống] Bảng Chat 8085 đã sẵn sàng!"]
            self.send_response(200);self.send_header("Content-Type","application/json");self.end_headers();self.wfile.write(json.dumps({"l":l}).encode())
        else:
            self.send_response(200);self.send_header("Content-Type","text/html; charset=utf-8");self.end_headers();self.wfile.write(HTML.encode())
    def do_POST(self):
        d=json.loads(self.rfile.read(int(self.headers.get("Content-Length",0))).decode())
        t=d.get("t","").strip()
        if t: open(CMD_FILE,"a",encoding="utf-8").write(t+"\n"); open(CHAT_LOG,"a",encoding="utf-8").write(("[LỆNH] " if t.startswith("/") else "[WEB] ")+t+"\n")
        self.send_response(200);self.end_headers();self.wfile.write(b"ok")
    def log_message(self,*a): pass
socketserver.TCPServer.allow_reuse_address=True
socketserver.TCPServer(("0.0.0.0",PORT),H).serve_forever()
