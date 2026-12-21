"""
本地预览服务器：托管前端构建产物 dist，并把 /api 反向代理到网关。

为什么需要它：
- 纯静态服务器（python -m http.server）没有代理能力，前端请求 /api/* 会 404；
- Vite dev server 自带代理，但本机 esbuild 子进程受运行环境限制无法启动；
- 因此用这个零依赖脚本同时提供「SPA 静态资源」+「API 反向代理」+「history 路由回退」。

用法：
    python serve.py [端口]                  # 默认监听 5173
    set GATEWAY=http://localhost:8090       # 可选：指定网关地址

网关地址默认 http://localhost:8090（不是 8080）。
原因：8080 是 Spring Boot 默认端口，本机其它项目（如 IDEA 里的 qk-management）
会抢占它，导致前端请求被别的应用拦截并返回 401，表现为"登录已过期"。
"""
import http.server
import os
import socketserver
import sys
import urllib.error
import urllib.request
from pathlib import Path

DIST = Path(__file__).parent / "dist"
# 网关地址支持环境变量覆盖，默认 8090（详见文件头说明）
GATEWAY = os.environ.get("GATEWAY", "http://localhost:8090")
PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 5173


class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(DIST), **kwargs)

    def log_message(self, fmt, *args):
        # 精简日志，避免刷屏
        sys.stderr.write("[serve] " + (fmt % args) + "\n")

    def _proxy(self):
        """把 /api/* 转发到网关，并原样回传状态码与响应体。"""
        length = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(length) if length else None

        req = urllib.request.Request(GATEWAY + self.path, data=body, method=self.command)
        # 透传关键请求头（尤其是 Authorization，网关要靠它做 JWT 鉴权）
        for h in ("Authorization", "Content-Type", "Accept"):
            if self.headers.get(h):
                req.add_header(h, self.headers[h])

        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                data = resp.read()
                self.send_response(resp.status)
                self.send_header(
                    "Content-Type", resp.headers.get("Content-Type", "application/json")
                )
                self.send_header("Content-Length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)
        except urllib.error.HTTPError as e:
            data = e.read()
            self.send_response(e.code)
            self.send_header("Content-Type", e.headers.get("Content-Type", "application/json"))
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
        except Exception as e:
            # 网关不可用时返回 JSON 错误，前端 axios 拦截器能正常提示
            msg = ('{"code":502,"message":"网关不可用: %s","data":null}' % str(e)).encode("utf-8")
            self.send_response(502)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(msg)))
            self.end_headers()
            self.wfile.write(msg)

    def do_GET(self):
        if self.path.startswith("/api"):
            return self._proxy()
        # SPA history 路由回退：非资源请求一律返回 index.html
        target = DIST / self.path.lstrip("/").split("?")[0]
        if not target.is_file() and "." not in self.path.split("/")[-1]:
            self.path = "/index.html"
        return super().do_GET()

    def do_POST(self):
        if self.path.startswith("/api"):
            return self._proxy()
        self.send_error(404)

    def do_PUT(self):
        if self.path.startswith("/api"):
            return self._proxy()
        self.send_error(404)

    def do_DELETE(self):
        if self.path.startswith("/api"):
            return self._proxy()
        self.send_error(404)


class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


if __name__ == "__main__":
    if not DIST.is_dir():
        sys.exit("未找到 dist 目录，请先执行 npm run build")
    with Server(("0.0.0.0", PORT), Handler) as httpd:
        print(f"TIDE 预览服务已启动: http://localhost:{PORT}  (API -> {GATEWAY})")
        httpd.serve_forever()