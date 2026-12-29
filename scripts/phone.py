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
    return {e.get(k):e.get("bounds") for e in ET.fromstring(xml).iter("node") for k in ("text","content-desc","hint") if e.get(k)}
def find(name,partial=False):
    for i in range(7):
        found=labels()
        if "Quickstep isn't responding" in found and "Wait" in found:
            x,y,r,b=map(int,re.findall(r'\d+',found["Wait"]))
            adb("shell","input","tap",(x+r)//2,(y+b)//2)
            time.sleep(1)
            continue
        for s,bounds in found.items():
            if s.casefold()==name.casefold() or (partial and name.casefold() in s.casefold()):
                print("Found",s,flush=True)
                return list(map(int,re.findall(r'\d+',bounds)))
        time.sleep(.6)
    raise AssertionError((name,found))
def tap(name,partial=False):
    x,y,r,b=find(name,partial)
    print("tap",name,x,y,r,b,flush=True)
    adb("shell","input","tap",(x+r)//2,(y+b)//2)
    time.sleep(.4)
def tap_field():
    # Material floating labels move into a separate accessibility node on some builds.
    labels()
    fields=[e for e in ET.parse(folder/"latest.xml").iter("node") if e.get("class")=="android.widget.EditText"]
    assert fields, "No input field"
    x,y,r,b=map(int,re.findall(r'\d+',fields[0].get("bounds")))
    adb("shell","input","tap",(x+r)//2,(y+b)//2)
    time.sleep(.7)
def menu():
    if "Back to Add Xpense" in labels():
        tap("Back to Add Xpense")
    tap("Menu")
def launch():
    print(adb("shell","am","start","-W","-n",pkg+"/.Icon0"))
    time.sleep(1)
try:
    import sys
    time.sleep(8)
    adb("install","-r",sys.argv[1] if len(sys.argv)>1 else "app/build/outputs/apk/debug/app-debug.apk")
    launch()
    find("Add Xpense")
    screen("home")
    tap("5")
    state=labels()
    print("Keypad",state,flush=True)
    if "Amount in rupees 0" in state:
        print("Key press not received, retrying once",flush=True)
        tap("5")
    find("Amount in rupees 5")
    tap("Food")
    def selected():
        labels()
        return any(e.get("content-desc")=="Food" and e.get("selected")=="true" for e in ET.parse(folder/"latest.xml").iter("node"))
    if not selected():
        tap("Food")
    assert selected(),"Category selection did not stick"
    screen("entry")
    tap("Add")
    find("Amount in rupees 0")
    screen("after-add")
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
    tap_field()
    adb("shell","input","text","4")
    if "mInputShown=true" in adb("shell","dumpsys","input_method"):
        adb("shell","input","keyevent","4")
    screen("budget-entry")
    tap("Save")
    find("Slow down",True)
    screen("warning")
    tap("Pet")
    find("Bean",True)
    screen("pet")
    menu()
    tap("Settings")
    find("Features")
    screen("settings")
    tap("Add Xpense")
    tap("Edit categories")
    find("Add category")
    screen("categories")
    menu()
    tap("Calculator")
    tap("2")
    tap("+")
    tap("3")
    tap("Use amount")
    find("Amount in rupees 5",True)
    menu()
    tap("Split bill")
    tap("Split equally")
    find("Person 1",True)
    screen("split")
    menu()
    tap("Loan log")
    tap("New loan")
    find("New loan",True)
    screen("loan")
    adb("shell","input","keyevent","4")
    menu()
    tap("Subscriptions and free trials")
    tap("New subscription or trial")
    find("Next due date",True)
    screen("trial")
    adb("shell","input","keyevent","4")
    menu()
    tap("Travel mode")
    tap("New travel expense")
    find("Update rate")
    screen("travel")
    print("Smoke test passed")
finally:
    screen("last")
    print(adb("logcat","-d","-s","AndroidRuntime:E","SQLiteLog:E","SQLiteDatabase:E")[-2000:])
    print(adb("logcat","-d","-b","crash")[-4000:])
