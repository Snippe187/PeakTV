import sys, os, time
sys.path.insert(0, os.path.dirname(__file__))
import phone_sim as sim
sim.HOST, sim.TOKEN = open(os.path.join(os.path.dirname(__file__), "..", "..", "backup", "phone_sim_token.txt")).read().split()
what = sys.argv[1]
if what == "link": print(sim.share(sim.TOKEN, "LINK https://www.youtube.com/watch?v=jNQXAC9IVRw")[0])
elif what == "photo": print(sim.send_file("design/logo-retro.png", "image/png", "../../Peak Test Foto.png"))
elif what == "video": print(sim.send_file("design/bootanim-vorschau.mp4", "video/mp4", "PeakTest Video.mp4"))
