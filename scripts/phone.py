"""Smoke test on a clean, disposable Android emulator."""
import subprocess as sp
import xml.etree.ElementTree as ET
from pathlib import Path
import time,re
folder=Path("screenshots")
folder.mkdir(exist_ok=True)
pkg="dev.parv.xpense"
def adb(*args):
    return sp.check_output(["adb",*map(str,args)],timeout=35).decode("utf8","replace")
def screen(name):
    (folder/(name+".png")).write_bytes(sp.check_output(["adb","exec-out","screencap","-p"]))
def labels():
    adb("shell","uiautomator","dump","/sdcard/window.xml")
    xml=adb("exec-out","cat","/sdcard/window.xml")
    (folder/"latest.xml").write_text(xml)
    return {e.get(k):e.get("bounds") for e in ET.fromstring(xml).iter("node") for k in ("text","content-desc") if e.get(k)}
def find(name,partial=False):
    for i in range(4):
        found=labels()
        for s,bounds in found.items():
            if s==name or (partial and name in s):
                print("Found",s,flush=True)
                return list(map(int,re.findall(r'\d+',bounds)))
        time.sleep(.6)
    raise AssertionError((name,found))
def tap(name,partial=False):
    x,y,r,b=find(name,partial)
    adb("shell","input","tap",(x+r)//2,(y+b)//2)
    time.sleep(.4)
def launch():
    print(adb("shell","am","start","-W","-n",pkg+"/.Icon0"))
    time.sleep(1)
try:
    adb("install","-r","app/build/outputs/apk/debug/app-debug.apk")
    launch()
    find("Add Xpense")
    screen("home")
    tap("5")
    tap("Food")
    tap("Add")
    tap("History")
    find("₹5",True)
    screen("history")
    adb("shell","am","force-stop",pkg)
    launch()
    tap("Insights")
    find("₹5",True)
    screen("insights")
    tap("Budgets")
    tap("Set budget")
    screen("budget")
    adb("shell","input","keyevent","4")
    tap("Pet")
    find("Bean",True)
    screen("pet")
    tap("Menu")
    tap("Settings")
    find("Features")
    screen("settings")
    print("Smoke test passed")
finally:
    screen("last")
    print(adb("logcat","-d","-b","crash")[-4000:])
