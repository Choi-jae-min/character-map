# caddy-check.sh가 쓰는 가짜 백엔드·화면. 본문을 끝까지 읽고 받은 바이트 수를 돌려준다.
# Upgrade: websocket 요청에는 101만 돌려준다 (프록시가 그대로 넘기는지만 본다).
import http.server, threading

class H(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def body_len(self):
        if "chunked" in self.headers.get("Transfer-Encoding", "").lower():
            n = 0
            while True:
                size = int(self.rfile.readline().split(b";")[0], 16)
                if size == 0:
                    self.rfile.readline()
                    return n
                n += len(self.rfile.read(size))
                self.rfile.readline()
        return len(self.rfile.read(int(self.headers.get("Content-Length") or 0)))

    def answer(self):
        if self.headers.get("Upgrade", "").lower() == "websocket":
            self.send_response(101)
            self.send_header("Upgrade", "websocket")
            self.send_header("Connection", "Upgrade")
            self.end_headers()
            self.close_connection = True
            return
        out = f"received={self.body_len()}\n".encode()
        self.send_response(200)
        self.send_header("Content-Length", str(len(out)))
        self.end_headers()
        self.wfile.write(out)

    do_GET = do_PUT = do_POST = answer

    def log_message(self, *args):
        pass

for port in (80, 8080):
    s = http.server.ThreadingHTTPServer(("", port), H)
    threading.Thread(target=s.serve_forever).start()
