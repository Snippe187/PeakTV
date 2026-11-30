"""Plays the phone: reads the pairing address from the QR code and talks to the box like PeakTV Remote.
usage: python phone_sim.py <qr text> ; prints results, never the codes."""
import socket, sys, urllib.parse, os

def conn(port, first):
    s = socket.create_connection((HOST, port), timeout=60)
    s.sendall((first + "\n").encode())
    f = s.makefile("rb")
    return s, f, f.readline().decode().strip()

def share(secret, command, data=b""):
    s, f, answer = conn(5700, "PEAKSHARE 1 %s Testhandy" % secret)
    if not answer.startswith("OK "):
        s.close(); return answer, None
    token = answer[3:]
    s.sendall((command + "\n").encode())
    try:
        s.sendall(data)
    except OSError:
        pass
    reply = f.readline().decode().strip() if command else "(gekoppelt)"
    s.close()
    return reply, token

def send_file(path, mime, name=None, size=None):
    data = open(path, "rb").read() if path else b""
    name = name or os.path.basename(path)
    return share(TOKEN, "FILE %d %s %s" % (len(data) if size is None else size, mime, urllib.parse.quote_plus(name)), data)[0]

if __name__ == "__main__":
    q = urllib.parse.urlparse(sys.argv[1])
    p = dict(urllib.parse.parse_qsl(q.query))
    HOST = p["host"]
    print("QR:", q.scheme, q.netloc, "Felder:", sorted(p), "Codelaengen:", len(p["cast"]), len(p["remote"]))
    print("falscher Code ->", share("000000", "")[0])
    _, TOKEN = share(p["cast"], "")
    print("Koppeln mit QR-Code ->", "OK" if TOKEN else "FEHLER")
    print("alter Code noch einmal ->", share(p["cast"], "")[0])
    s, f, a = conn(5600, "PAIR " + p["remote"]); s.close()
    print("Fernbedienung koppeln mit QR-Code ->", a.split()[0])
    for bad in ("file:///sdcard/x", "intent://x#Intent;end", "market://details?id=x", "http://"):
        print("verbotener Link", bad.split(":")[0], "->", share(TOKEN, "LINK " + bad)[0])
    print("Textdatei ->", send_file(None, "text/plain", "a.txt", 5))
    print("Riesendatei ->", send_file(None, "video/mp4", "gross.mp4", 10**12))
    step = sys.argv[2] if len(sys.argv) > 2 else ""
    open(os.path.join(os.path.dirname(sys.argv[0]) or ".", "..", "..", "backup", "phone_sim_token.txt"), "w").write(HOST + " " + TOKEN)
