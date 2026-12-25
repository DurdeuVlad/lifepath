"""Plays a few seconds with a real client against a real server.

A server boot never loads the client's mixins, and reach and gravity only work
when client and server agree. This drives the client with X11 key presses and
mouse clicks, sets the scene and reads the result over RCON.

Usage: client_test.py <player> <rcon port> <password> <block reach,entity reach,gravity>
Needs DISPLAY (the client's display) and python3-xlib. The world is a flat one,
the client is started with --quickPlayMultiplayer by the caller.
"""
import os
import re
import socket
import struct
import subprocess
import sys
import time

from Xlib import X, XK, display
from Xlib.ext import xtest

PLAYER, PORT, PASSWORD = sys.argv[1], int(sys.argv[2]), sys.argv[3]
BLOCK_REACH, ENTITY_REACH, GRAVITY = sys.argv[4].split(",")
Y = -60  # first air layer above the flat world's grass
screen = display.Display()
failures = []


class Rcon:
    def __init__(self):
        self.sock = socket.create_connection(("127.0.0.1", PORT))
        self.send(3, PASSWORD)

    def send(self, kind, text):
        body = struct.pack("<ii", 1, kind) + text.encode() + b"\0\0"
        self.sock.sendall(struct.pack("<i", len(body)) + body)
        length = struct.unpack("<i", self.read(4))[0]
        return self.read(length)[8:-2].decode("utf8", "replace")

    def read(self, count):
        data = b""
        while len(data) < count:
            part = self.sock.recv(count - len(data))
            if not part:
                raise ConnectionError("server closed the RCON connection")
            data += part
        return data

    def __call__(self, *commands):
        answer = ""
        for command in commands:
            answer = self.send(2, command)
        return answer


run = Rcon()


def key(name, seconds=0.1):
    code = screen.keysym_to_keycode(XK.string_to_keysym(name))
    xtest.fake_input(screen, X.KeyPress, code)
    screen.sync()
    time.sleep(seconds)
    xtest.fake_input(screen, X.KeyRelease, code)
    screen.sync()


def click(seconds=0.1):
    xtest.fake_input(screen, X.ButtonPress, 1)
    screen.sync()
    time.sleep(seconds)
    xtest.fake_input(screen, X.ButtonRelease, 1)
    screen.sync()


def number(command):
    """The number a data or attribute command answers with."""
    answer = run(command)
    found = re.search(r"(?:data|is|value):? ?\[?(-?[\d.]+)", answer)
    if not found:
        raise AssertionError(f"no number in the answer to '{command}': {answer}")
    return float(found.group(1))


def base(attribute, value):
    """Sets the base value of one of the player's attributes."""
    answer = run(f"attribute {PLAYER} {attribute} base set {value}")
    if "set to" not in answer:
        raise AssertionError(answer)


def screenshot(name):
    subprocess.run(["import", "-window", "root", f"client-{name}.png"], check=False)


def screen_text(name):
    """What a screenshot says, for the log."""
    try:
        found = subprocess.run(["tesseract", f"client-{name}.png", "-", "--psm", "11"],
                capture_output=True, text=True, check=False).stdout
    except FileNotFoundError:
        return
    print("     on screen:", " | ".join(found.split("\n\n"))[:600].replace("\n", " "), flush=True)


def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name, detail, flush=True)
    if not ok:
        failures.append(name)
        shot = "fail-" + re.sub(r"\W+", "-", name)
        screenshot(shot)
        screen_text(shot)


def digs_at(distance):
    """Whether the player breaks a dirt block that many blocks ahead."""
    run(f"fill 0 {Y + 1} 1 0 {Y + 1} 12 air", f"setblock 0 {Y + 1} {distance} dirt",
        f"item replace entity {PLAYER} weapon.mainhand with diamond_shovel",
        f"tp {PLAYER} 0.5 {Y} 0.5 0 0")
    time.sleep(1)
    click(1.5)
    time.sleep(0.5)
    gone = "passed" not in run(f"execute if block 0 {Y + 1} {distance} dirt").lower()
    run(f"setblock 0 {Y + 1} {distance} air")
    return gone


def hits_at(distance):
    """Whether the player hits a pig that many blocks ahead."""
    run("kill @e[type=pig]", f"clear {PLAYER}",
        f"summon pig 0.5 {Y} {distance + 0.5} {{NoAI:1b,Tags:[\"target\"]}}",
        f"tp {PLAYER} 0.5 {Y} 0.5 0 {60 / distance + 2:.0f}")
    time.sleep(1.5)
    click()
    time.sleep(0.7)
    health = number("data get entity @e[tag=target,limit=1] Health")
    run("kill @e[type=pig]")
    return health < 10


def jump_height():
    """How far up one press of the jump key takes the player."""
    run(f"tp {PLAYER} 0.5 {Y} 0.5 0 0")
    time.sleep(1)
    key("space")
    top = Y
    end = time.time() + 1.5
    while time.time() < end:
        top = max(top, float(re.search(r"\[.*?, (-?[\d.]+)d,",
                run(f"data get entity {PLAYER} Pos")).group(1)))
    return top - Y


def main():
    deadline = time.time() + 240
    while PLAYER not in run("list"):
        if time.time() > deadline:
            screenshot("fail-join")
            screen_text("fail-join")
            sys.exit("::error::the client never joined the server")
        time.sleep(1)
    run("gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set noon",
        "kill @e[type=!player]")
    time.sleep(10)
    screenshot("joined")
    screen_text("joined")
    # A new character: the species screen is open. After choosing by command,
    # Escape closes it.
    run(f"lifepath species set {PLAYER} lifepath:human",
        f"lifepath specialization set {PLAYER} lifepath:miner",
        f"gamemode survival {PLAYER}")
    time.sleep(1)
    # A slow machine can still be opening the screen, so go by the result.
    for _ in range(8):
        key("Escape")
        time.sleep(2)
        if jump_height() > 1:
            break
    else:
        screenshot("fail-control")
        screen_text("fail-control")
        sys.exit("::error::the keyboard never moved the player")

    check("block 7 away is out of reach", not digs_at(7))
    base(BLOCK_REACH, 8)
    check("block 7 away with 8 blocks of reach", digs_at(7))
    base(BLOCK_REACH, 4.5)

    check("pig 3 away is hit", hits_at(3))
    check("pig 5 away is out of reach", not hits_at(5))
    base(ENTITY_REACH, 6)
    check("pig 5 away with 6 blocks of reach", hits_at(5))
    base(ENTITY_REACH, 3)

    normal = jump_height()
    base(GRAVITY, 0.03)
    light = jump_height()
    base(GRAVITY, 0.08)
    check("low gravity jumps higher", 1.0 < normal < 1.5 and light > 2 * normal,
            f"{normal:.2f} then {light:.2f} blocks")

    run(f"lifepath species set {PLAYER} lifepath:anima",
        f"lifepath morph set {PLAYER} lifepath:wolf")
    time.sleep(1)
    before = number(f"attribute {PLAYER} generic.attack_damage get")
    key("g")
    time.sleep(2)
    after = number(f"attribute {PLAYER} generic.attack_damage get")
    key("F5")
    time.sleep(1)
    screenshot("wolf")
    check("the ability key turns an Anima into a wolf", after > before,
            f"attack {before} then {after}")
    key("o")
    time.sleep(1)
    screenshot("character")
    key("Escape")

    check("the client is still connected", PLAYER in run("list"))
    if failures:
        sys.exit("::error::client test failed: " + ", ".join(failures))


main()
