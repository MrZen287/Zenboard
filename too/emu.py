"""Thử bàn phím trên máy ảo qua adb: gõ, vuốt, chụp màn hình vào thư mục shots."""
import os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

OUT = "shots"
os.makedirs(OUT, exist_ok=True)
PKG = os.environ.get("ZEN_TEST_PACKAGE","vn.labansung.preview")
results = []


def sh(cmd, check=False):
    r = subprocess.run(["adb", "shell", cmd], capture_output=True, text=True, errors="replace", timeout=90)
    if check and r.returncode:
        print(cmd, r.stdout, r.stderr)
    return r.stdout.strip()


def shot(name):
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)


def nodes(tries=4):
    # Giao diện còn đang vẽ thì uiautomator có thể trả lỗi "không lấy được trạng thái rảnh".
    for _ in range(tries):
        if "dumped" in sh("uiautomator dump /sdcard/u.xml").lower():
            try:
                return list(ET.fromstring(sh("cat /sdcard/u.xml")).iter("node"))
            except ET.ParseError:
                pass
        time.sleep(.8)
    return []


def field():
    """Ô nhập đang có focus."""
    edits = [n for n in nodes() if n.get("class") == "android.widget.EditText"]
    return next((n for n in edits if n.get("focused") == "true"), edits[0] if edits else None)


def text():
    n = field()
    return "" if n is None else n.get("text")


def center(n):
    a = list(map(int, re.findall(r"\d+", n.get("bounds"))))
    return (a[0] + a[2]) // 2, (a[1] + a[3]) // 2


def check(name, got, want):
    ok = want(got) if callable(want) else got == want
    results.append((ok, name, got))
    print("ĐẠT " if ok else "HỎNG", name, repr(got), flush=True)


class Keys:
    """Vị trí phím theo công thức bố cục trong Board.kt."""

    def __init__(self, w, h, dpi, low=None):
        d = dpi / 160
        px = lambda r: round(r * d / 2.7125)
        wide = w / d >= 600
        self.w, self.split = w, wide
        row = min(px(153 if wide else 149) - (0 if wide else int(3 * d)), int(d * max(34, int(h / d) // 10)))
        pad = px(170 if wide else 145) if low is None else low
        y = h - pad - row / 2
        self.pos = {}
        out, unit = (101, 127.4) if wide else (15, 105)
        rows = (["qwert|yuiop", "/asdfg|hjkl/", "<<<zxcv|bnm<<<"] if wide else ["qwertyuiop", "/asdfghjkl/", "<<<zxcvbnm<<<"])
        for i, line in enumerate(rows):
            x, spots = out, []
            for c in line:
                if c == "|":
                    x += 490
                elif c in "/<":
                    x += unit / 2
                else:
                    spots.append((c, x + unit / 2))
                    x += unit
            total = x + out
            for c, at in spots:
                self.pos[c] = (int(at / total * w), int(y - row * (3 - i)))
        self.top = int(y - row * 4 + px(10))
        f = (1.5 + 1 + 1.75) if wide else (1.5 + 1 + 2.5)
        total = 2 * out + unit * ((1.5 + 1 + 3.5 + 3 + 1 + 1.5) if wide else 10) + (382 if wide else 0)
        at = lambda u, extra=0: (int((out + unit * u + extra) / total * w), int(y))
        self.pos[" "] = at(f)
        self.pos[","] = at(2)
        self.pos["mode"] = at(.75)
        end = (11.5, 382) if wide else (10, 0)
        self.pos["\n"] = at(end[0] - .75, end[1])
        self.pos["."] = at(end[0] - 2, end[1])
        self.pos["<"] = (int((total - out - unit * .7) / total * w), int(y - row))
        self.row = row

    def tap(self, s, wait=.05):
        for c in s:
            x, y = self.pos[c]
            sh(f"input tap {x} {y}")
            time.sleep(wait)

    def clear(self):
        sh("input keycombination 113 29; input keyevent KEYCODE_DEL")
        time.sleep(.6)

    def flick(self, c, name=None):
        x, y = self.pos[c]
        r = self.row
        sh(f"input motionevent DOWN {x} {y};" + ";".join(f"input motionevent MOVE {x} {int(y - r * i / 8)}" for i in range(1, 7)))
        if name:
            shot(name)
        sh(f"input motionevent UP {x} {int(y - r * .75)}")
        time.sleep(.6)


def page(k, w, a, b, y, name):
    """Lật trang chậm theo ngón tay, chụp giữa chừng rồi thả."""
    steps = [int(w * (a + (b - a) * i / 10)) for i in range(11)]
    sh(f"input motionevent DOWN {steps[0]} {y};" + ";".join(f"input motionevent MOVE {x} {y}" for x in steps[1:]))
    shot(name)
    sh(f"input motionevent UP {steps[-1]} {y}")
    time.sleep(1.2)


def copy_all(k, words):
    """Gõ rồi chọn hết và sao chép bằng tổ hợp phím."""
    k.clear(); k.tap(words)
    time.sleep(.4)
    sh("input keycombination 113 29"); time.sleep(.3)
    sh("input keycombination 113 31"); time.sleep(.9)
    sh("input keyevent 123")


def clips(tag, w, k, dpi):
    d = dpi / 160
    y = int(k.top - k.row / 2 + 10 * d / 2.7125 - 4 * d / 2.7125 - 23 * d)
    open_field()
    for words in ("tooi ddang tren dduowngf veef nhaf ", "canf ", "xin chaof ", "howm nay trowif ddepj quas ", "mua suwax ", "carm own banj nhieeuf "):
        copy_all(k, words)
    k.clear(); time.sleep(.5)
    shot(f"{tag}-dan-1")
    sh(f"input tap {int(50 * d)} {y}"); time.sleep(.6)
    check(f"{tag} chạm viên đầu để dán", text().lower().strip(), lambda t: t.startswith("cảm ơn"))
    k.clear()
    sh(f"input motionevent DOWN {int(w * .7)} {y};" + ";".join(f"input motionevent MOVE {int(w * (.7 - .06 * i))} {y}" for i in range(1, 10)) + f";input motionevent UP {int(w * .16)} {y}")
    time.sleep(1); shot(f"{tag}-dan-2-keo")
    check(f"{tag} kéo ngang không dán nhầm", text().strip(), lambda t: t in ("", "Gõ thử ở đây"))
    before = field().get("bounds")
    # Quay màn hình vì hiệu ứng ngắn hơn thời gian chụp một ảnh.
    rec = subprocess.Popen(["adb", "shell", f"screenrecord --time-limit 6 /sdcard/{tag}.mp4"])
    time.sleep(1.5)
    sh(f"input tap {int(w - 24 * d - (0 if w < 1200 else 0))} {y}")
    rec.wait(timeout=60); time.sleep(1)
    subprocess.run(["adb", "pull", f"/sdcard/{tag}.mp4", f"{OUT}/{tag}-tan-bui.mp4"], capture_output=True)
    shot(f"{tag}-dan-3-dong")
    copy_all(k, "tieengs vieetj "); k.clear()
    shot(f"{tag}-dan-4-lai")
    sh(f"input swipe {int(60 * d)} {y} {int(60 * d)} {int(y - 60 * d)} 150"); time.sleep(1.2)
    shot(f"{tag}-dan-5-bo")
    sh(f"input tap {int(50 * d)} {y}"); time.sleep(.5)
    check(f"{tag} bỏ viên rồi thì không dán được nữa", text().strip(), lambda t: "việt" not in t.lower())


def settings_pages(tag):
    restart(); sh(f"am start -W -n {PKG}/vn.labansung.Settings"); time.sleep(2)
    # Trang chủ dựng dần các hình mẫu; chờ danh sách sẵn sàng thay vì đoán theo giờ cố định.
    for _ in range(12):
        if any(n.get("text") == "Giao diện" for n in nodes(1)):
            break
        time.sleep(.8)
    shot(f"{tag}-cai-dat")
    # Theo đúng thứ tự trên màn hình, chỉ cần cuộn xuống dần.
    for i, name in enumerate(("Giao diện", "Phím và hiệu ứng", "Âm thanh và rung", "Bố cục và cỡ", "Cử chỉ và thanh công cụ", "Gõ tiếng Việt", "Sửa lỗi và gợi ý", "Gõ tắt", "Mẫu câu", "Nói để gõ", "Bộ nhớ tạm và mã", "Sao lưu", "Báo lỗi gõ", "Giới thiệu")):
        for _ in range(4):
            n = next((n for n in nodes() if n.get("text") == name), None)
            if n is not None:
                break
            sh("input swipe 500 1700 500 900 200"); time.sleep(.8)
        if n is None:
            check(f"{tag} mở trang {name}", "không thấy", "thấy"); continue
        x, y = center(n)
        sh(f"input tap {x} {y}"); time.sleep(1.2)
        shot(f"{tag}-cai-dat-{i + 1}")
        sh("input keyevent 4"); time.sleep(1)
    check(f"{tag} quay về trang đầu", any(n.get("text") == "Zenboard" for n in nodes()), True)


def prefs(**kw):
    """Ghi thẳng cài đặt của bản Test (bản debug nên dùng được run-as)."""
    sh(f"am force-stop {PKG}")
    kw.setdefault("coach", 99999)  # lớp hướng dẫn che chỗ của các bài thử khác
    rows = "".join(f'<boolean name="{k}" value="{str(v).lower()}"/>' if isinstance(v, bool) else f'<int name="{k}" value="{v}"/>' for k, v in kw.items())
    with open("prefs.xml", "w") as f:
        f.write(f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name=\"foldGeometry\" value=\"true\"/>{rows}</map>")
    subprocess.run(["adb", "push", "prefs.xml", "/data/local/tmp/prefs.xml"], capture_output=True)
    sh(f"run-as {PKG} mkdir -p shared_prefs files; run-as {PKG} cp /data/local/tmp/prefs.xml shared_prefs/prefs.xml", True)


def looks():
    """Các giao diện, ảnh nền, VNI và gợi ý tiếng Anh."""
    from PIL import Image, ImageDraw
    im = Image.new("RGB", (900, 1200))
    d = ImageDraw.Draw(im)
    for y in range(1200):
        d.line([(0, y), (900, y)], fill=(250 - y // 8, 140 + y // 20, 90 + y // 8))
    for i in range(9):
        d.ellipse([i * 110 - 40, 300 + (i * 173) % 700, i * 110 + 120, 460 + (i * 173) % 700], fill=(40 + i * 22, 70 + i * 9, 160 - i * 10))
    im.save("nen.jpg")
    subprocess.run(["adb", "push", "nen.jpg", "/data/local/tmp/nen.jpg"], capture_output=True)
    sh("chmod 644 /data/local/tmp/nen.jpg")
    k = Keys(1080, 2520, 420)
    prefs(skin=1); open_field(); k.clear(); shot("da-berry"); k.tap("xin chafo ")
    time.sleep(1.5); shot("da-berry-goiy")
    check("BlackBerry gõ được", text(), "Xin chào ")
    k.clear(); x, y = k.pos["e"]; sh(f"input swipe {x} {y} {x} {y} 700"); time.sleep(.4)
    check("BlackBerry giữ phím e ra 2", text(), "2")
    k.clear()
    sh(f"run-as {PKG} cp /data/local/tmp/nen.jpg files/nen.jpg", True)
    prefs(skin=2); open_field(); k.clear(); k.tap("tooi "); time.sleep(.5); shot("da-kinh")
    check("Enter không hiện dấu tick", any(n.get("text") == "✓" for n in nodes()), False)
    page(k, 1080, .85, .35, k.top, "da-kinh-lat"); shot("da-kinh-emoji")
    for name, kw in (("samsung", dict(skin=0, clear=60)), ("berry", dict(skin=1, clear=50)), ("kinh", dict(skin=2, clear=80))):
        prefs(photo=True, **kw); open_field(); k.clear(); k.tap("tooi "); time.sleep(1.5); shot(f"da-anh-{name}")
    copy_all(k, "xin chafo "); time.sleep(1); shot("da-anh-dan")
    page(k, 1080, .85, .35, k.top, "da-anh-lat")
    sh("cmd uimode night yes"); time.sleep(2)
    prefs(skin=2); open_field(); k.clear(); time.sleep(.5); shot("da-kinh-toi")
    sh("cmd uimode night no"); time.sleep(2)
    prefs(skin=2, photo=True); restart(); sh(f"am start -W -n {PKG}/vn.labansung.Settings"); time.sleep(2)
    for _ in range(3):
        n = next((n for n in nodes() if n.get("text") == "Giao diện"), None)
        if n is not None:
            break
        sh("input swipe 500 1700 500 900 200"); time.sleep(.8)
    if n is not None:
        x, y = center(n); sh(f"input tap {x} {y}"); time.sleep(1.5); shot("trang-giao-dien")
        sh("input swipe 500 1900 500 700 200"); time.sleep(1); shot("trang-giao-dien-2")
    check("có trang Giao diện", n is not None, True)
    # VNI: hàng số nằm trên hàng q.
    prefs(input=1); open_field()
    for i, c in enumerate("1234567890"):
        k.pos[c] = (k.pos["qwertyuiop"[i]][0], k.top)
    for keys, want in (("tie6ng1 ", "tiếng "), ("d9uong72 ", "đường "), ("viet65 ", "việt "), ("nam 2026", "nam 2026")):
        k.clear(); k.tap(keys); time.sleep(.3)
        check(f"VNI {keys.strip()}", text().lower(), want)
    prefs(); open_field(); k.clear(); k.tap("hel"); time.sleep(.6); shot("tieng-anh")
    k.flick("p")
    check("vuốt chọn từ tiếng Anh", text().lower(), "help ")
    sh("wm size 1968x2184"); time.sleep(3)
    for i, name in ((1, "berry"), (2, "kinh")):
        prefs(skin=i); open_field(); time.sleep(3); shot(f"da-rong-{name}")
    sh("wm size 1080x2520")


def no_digits():
    """Ẩn hàng số: giữ phím để gõ số, vuốt hàng trên cùng mở emoji, VNI vẫn có hàng số."""
    def height():
        shown = re.findall(r"touchable(?:Region| region)=SkRegion\(\((\d+),(\d+),(\d+),(\d+)\)", sh("dumpsys window InputMethod"))
        return int(shown[0][3]) - int(shown[0][1]) if shown else 0
    for tag, w, h in (("hep", 1080, 2520), ("rong", 1968, 2184)):
        sh(f"wm size {w}x{h}"); time.sleep(3)
        k = Keys(w, h, 420)
        top = k.pos["q"][1]
        prefs(); open_field(); k.clear(); full = height()
        prefs(hideDigits=True); open_field(); k.clear(); shot(f"an-so-{tag}")
        bare = height()
        check(f"{tag} bàn phím thấp hơn khi ẩn hàng số", (full, bare), lambda t: t[0] == 0 or t[1] < t[0])
        k.tap("xin chafo "); check(f"{tag} ẩn số vẫn gõ được", text(), "Xin chào ")
        for i, c in enumerate("qwertyuiop"):
            k.clear(); x, y = k.pos[c]; sh(f"input swipe {x} {y} {x} {y} 700"); time.sleep(.3)
            check(f"{tag} giữ {c}", text(), str((i + 1) % 10))
        k.clear(); k.tap("toi"); x, y = k.pos["q"]; sh(f"input swipe {x} {y} {x} {y} 700"); time.sleep(.3)
        check(f"{tag} giữ q sau chữ", text().lower(), "toi1")
        k.clear(); k.tap("kh"); time.sleep(.8); shot(f"an-so-{tag}-goi-y"); k.flick("o"); time.sleep(.3)
        check(f"{tag} vuốt chọn từ trên hàng trên cùng", text().lower(), lambda t: t.startswith("kh") and t.endswith(" "))
        k.clear(); k.tap("toi"); page(k, w, .85, .35, top, f"an-so-{tag}-lat"); shot(f"an-so-{tag}-emoji")
        check(f"{tag} vuốt mở emoji không gõ thêm chữ", text().lower(), "toi")
        sh(f"input tap {int(w * .2)} {int(top + k.row * 1.3)}"); time.sleep(.5)
        check(f"{tag} mở được emoji", text(), lambda t: any(ord(c) > 0x2600 for c in t))
        check(f"{tag} trang emoji cao bằng trang chữ", height() - bare, lambda n: abs(n) <= 4)
        page(k, w, .2, .7, top + k.row, f"an-so-{tag}-ve")
        k.clear(); k.tap(["mode"]); time.sleep(.6); shot(f"an-so-{tag}-ky-hieu")
        check(f"{tag} trang ký hiệu cao bằng trang chữ", height() - bare, lambda n: abs(n) <= 6)
        y = int(k.pos[" "][1] + k.row / 2 - k.row * .8 * 4.5)
        sh(f"input tap {k.pos['q'][0]} {y}"); time.sleep(.4)
        check(f"{tag} trang ký hiệu có hàng số", text(), "1")
        prefs(hideDigits=True, input=1); open_field(); k.clear(); shot(f"an-so-{tag}-vni")
        for i, c in enumerate("1234567890"):
            k.pos[c] = (k.pos["qwertyuiop"[i]][0], k.top)
        k.tap("tie6ng1 "); check(f"{tag} VNI vẫn có hàng số", text().lower(), "tiếng ")
    sh("wm size 1080x2520"); time.sleep(3)
    prefs(hideDigits=True, skin=1); open_field(); shot("an-so-berry")
    prefs(hideDigits=True, skin=2); open_field(); shot("an-so-kinh")
    prefs()


def buttons():
    """Hình nút, khoảng cách, hiệu ứng khi bấm, từ gợi ý trên thanh."""
    k = Keys(1080, 2520, 420)
    d = 420 / 160
    y = int(k.top - k.row / 2 + 6 * d / 2.7125 - 23 * d)
    prefs(hintPlace=1); open_field(); k.clear(); time.sleep(1); shot("thanh-0")
    k.tap("cam"); time.sleep(1.2); shot("thanh-1")
    sh(f"input tap {int(45 * d)} {y}"); time.sleep(.8)
    check("chạm từ trên thanh", text().lower(), lambda t: len(t) > 3 and t.endswith(" "))
    shot("thanh-2")
    copy_all(k, "xin chafo "); k.clear(); time.sleep(1); shot("thanh-3-dan")
    k.tap("tooi"); time.sleep(1); shot("thanh-4-go-tiep")
    prefs(hintPlace=0); open_field(); k.clear(); k.tap("khoong bie"); time.sleep(1.2); shot("cum-tren-phim")
    for i, (skin, x, yy) in enumerate(((0, 50, 50), (2, 50, 50), (0, 20, 20), (2, 60, 60), (2, 50, 50), (0, 50, 50))):
        prefs(skin=skin, shape=i, gapX=x, gapY=yy); open_field(); k.clear(); time.sleep(1); shot(f"nut-{i}")
    for i, name in ((3, "sang"), (4, "song"), (5, "hat"), (6, "neon"), (7, "bong")):
        prefs(press=i, skin=2 if i % 2 else 0); open_field(); k.clear()
        rec = subprocess.Popen(["adb", "shell", f"screenrecord --time-limit 4 /sdcard/{name}.mp4"])
        time.sleep(1.3); k.tap("dgkcn", .2); rec.wait(timeout=60); time.sleep(.5)
        subprocess.run(["adb", "pull", f"/sdcard/{name}.mp4", f"{OUT}/hieu-ung-{name}.mp4"], capture_output=True)


def learns():
    """Tự học: sửa lại chữ gõ sai, cụm riêng, xóa thì quên, dữ liệu còn sau khi khởi động lại."""
    k = Keys(1080, 2520, 420)
    prefs(); open_field(); k.clear()
    for _ in range(2):  # chọn chữ sửa bằng cách xóa rồi gõ lại
        k.tap("tieegn"); k.tap("<<"); k.tap("ngs "); time.sleep(.4); k.clear()
    for _ in range(3):
        k.tap("mai ddi phuowjt vowis nhosm "); time.sleep(.3); k.clear()
    k.tap("mai ddi "); time.sleep(1); shot("hoc-1-cum")
    k.flick("p", "hoc-2-vuot"); time.sleep(.5); shot("hoc-3")
    check("cụm riêng đã học", text().lower(), lambda t: t.startswith("mai đi phượt"))
    time.sleep(22); k.clear()  # chờ ghi xuống tệp
    restart(); open_field(); k.clear(); k.tap("mai ddi "); time.sleep(1); k.flick("p", "hoc-4"); time.sleep(.5)
    check("vẫn nhớ sau khi mở lại", text().lower(), lambda t: t.startswith("mai đi phượt"))
    k.clear(); k.tap("anh "); time.sleep(.6); shot("hoc-5-anh")
    for layout in (0, 1, 2):
        prefs(layoutClosed=layout); open_field(); shot(f"hoc-6-gap-{layout}")


def tools():
    """Gõ dấu sau, xóa, hiệu ứng sửa chữ, thanh tiện ích và các trang của nó, bàn phím nổi."""
    k = Keys(1080, 2520, 420)
    d = 420 / 160
    prefs(); open_field(); k.clear()
    for keys, want in (("duocdwj ", "được "), ("duocjwd ", "được "), ("duowwcdj ", "được "), ("uocwws ", "ước ")):
        k.tap(keys, .1); time.sleep(.5); check(f"gõ {keys.strip()}", text().lower(), want); k.clear()
    k.tap("ooooo", .1); time.sleep(.4); check("ooooo", text().lower(), "oooo")
    k.tap("<<<", .2); time.sleep(.4); check("xóa ba chữ", text().lower(), "o"); k.clear()
    # Máy ảo quay phim không kịp nên cho hiệu ứng chạy chậm 12 lần rồi chụp từng ảnh.
    sh("settings put global animator_duration_scale 12"); open_field()
    for tag, keys in (("tieng", "tiegns "), ("duoc", "ddc ")):
        k.clear(); time.sleep(1); k.tap(keys, .1)
        for i in range(10):
            shot(f"sua-{tag}-{i}"); time.sleep(.35)
        time.sleep(4)
    sh("settings put global animator_duration_scale 1"); open_field()
    bar = int(k.top - k.row / 2 + 4 * d / 2.7125 - 22 * d)
    spots = {n: int(1080 * (i + .5) / 6.145) for i, n in enumerate(("clip", "snip", "edit", "size", "settings"))}
    spots["more"] = int(1080 * 5.27 / 6.145)

    def hold():
        x, y = k.pos[","]
        sh(f"input swipe {x} {y} {x} {y} 700"); time.sleep(1)

    def tool(name, shows=None):
        if name == "mic":
            x, y = k.pos["mode"]
            sh(f"input swipe {x} {y} {x} {y} 650")
        else:
            hold()
            if name == "float":
                sh(f"input tap {spots['more']} {bar}")
                time.sleep(.6)
                spots["float"] = int(1080 * .5 / 4.145)
            sh(f"input tap {spots[name]} {bar}")
        time.sleep(1.2)
        shot(f"tien-ich-{shows or name}")
    x, y = k.pos["<"]
    k.clear(); k.tap("xin chafo cacs banj "); time.sleep(.4)
    sh(f"input swipe {x} {y} {x - int(36 * d * 2.5)} {y} 250"); time.sleep(.6)
    check("vuốt phím xóa bỏ hai từ", text().lower(), "xin chào ")
    sh(f"input motionevent DOWN {x} {y}; input motionevent MOVE {x - 300} {y}; input motionevent MOVE {x - 5} {y}; input motionevent UP {x - 5} {y}"); time.sleep(.6)
    check("kéo về chỗ cũ thì không xóa", text().lower(), "xin chào ")
    sx, sy = k.pos[" "]
    for i, (name, want) in enumerate((("VNI", "dduowcj"), ("Telex", "được"))):
        k.clear(); sh(f"input swipe {sx} {sy} {sx} {sy} 700"); time.sleep(.8); shot(f"kieu-go-{i}")
        sh(f"input tap {int(1080 * ((1.5 if i == 0 else .5) / 3.6))} {bar}"); time.sleep(.8)
        k.tap("dduowcj "); time.sleep(.5); check(f"giữ phím cách chọn {name}", text().lower().strip(), want)
    k.clear(); k.tap("xin chafo cacs banj ")
    hold(); shot("tien-ich-thanh"); hold()
    tool("edit")
    top, left = k.top - int(k.row * .55), 6 * d
    # Trang chỉnh văn bản cao 290dp, bốn hàng bốn cột, nằm sát mép dưới vùng phím.
    foot = 2520 - round(145 * d / 2.7125)
    cell = lambda c, r: (int(left + (1080 - 2 * left) * (c + .5) / 4), int(foot - 290 * d + 5 * d + 282 * d * (r + .5) / 4))

    def press(c, r):
        x, y = cell(c, r); sh(f"input tap {x} {y}"); time.sleep(.6)
    press(1, 3); press(3, 0); check("chọn hết rồi cắt", text() in ("", "Gõ thử ở đây"), True)
    press(3, 2); check("dán lại", text().strip().lower(), "xin chào các bạn")
    press(0, 0); shot("tien-ich-hoan-tac"); check("hoàn tác", text() in ("", "Gõ thử ở đây"), True)
    press(2, 0); check("làm lại", text().strip().lower(), "xin chào các bạn")
    press(1, 1); press(0, 2); shot("tien-ich-boi-den"); press(2, 3); check("bôi đen rồi xóa", text() in ("", "Gõ thử ở đây"), True)
    press(0, 3); time.sleep(.6); shot("tien-ich-ve-phim"); k.tap("dduwowcj "); check("gõ tiếp sau khi đóng", text().lower().strip(), "được")
    tool("snip")
    sh(f"input tap 540 {int(foot - 150 * d)}"); time.sleep(2); shot("mau-cau-cai-dat")
    n = next((n for n in nodes() if n.get("text") == "Thêm mẫu câu"), None)
    check("mở trang mẫu câu", n is not None, True)
    if n is not None:
        e = []
        for _ in range(6):
            x, y = center(n); sh(f"input tap {x} {y}"); time.sleep(2)
            e = [m for m in nodes() if m.get("class") == "android.widget.EditText"]
            if len(e) >= 2:
                break
        for i, v in enumerate(("Ngan hang", "So tai khoan 0123")):
            e = [m for m in nodes() if m.get("class") == "android.widget.EditText"]
            x, y = center(e[i]); sh(f"input tap {x} {y}"); time.sleep(.8); sh(f"input text '{v.replace(' ', '%s')}'"); time.sleep(.8)
        shot("mau-cau-them")
        n = next((n for n in nodes() if (n.get("text") or "").lower() == "lưu"), None)
        x, y = center(n); sh(f"input tap {x} {y}"); time.sleep(1.5); shot("mau-cau-da-luu")
        check("lưu mẫu câu", any(m.get("text") == "Ngan hang" for m in nodes()), True)
        open_field(); k.clear(); tool("snip", "snip-co")
        sh(f"input tap 400 {int(foot - 290 * d + 80 * d)}"); time.sleep(1); check("dán mẫu câu", text(), "So tai khoan 0123")
    open_field(); k.clear(); k.tap("duoc ", .1)
    hold(); sh(f"input tap {spots['more']} {bar}"); time.sleep(.8); shot("tien-ich-them")
    sh(f"am start -n {PKG}/vn.labansung.Settings --activity-clear-top --activity-single-top --es page report"); time.sleep(2); shot("bao-loi")
    check("trang báo lỗi có phím vừa gõ", any("c→duoc" in (m.get("text") or "").lower() for m in nodes()), True)
    sh(f"pm grant {PKG} android.permission.RECORD_AUDIO"); open_field(); k.clear(); tool("mic"); time.sleep(4); shot("tien-ich-mic-2")
    open_field(); k.clear(); tool("float", "noi")
    n = sh("dumpsys window InputMethod | grep -m3 -iE 'touchable region|mGivenContentInsets|frame='")
    print(n)
    bottom = lambda: max([center(m)[1] for m in nodes()] or [0])
    check("bàn phím nổi không đẩy ứng dụng", bottom() > 2000, True)
    for i, (x0, y0, x1, y1) in enumerate(((540, 1490, 540, 700), (540, 700, 300, 1100))):
        sh(f"input swipe {x0} {y0} {x1} {y1} 500"); time.sleep(.8); shot(f"noi-keo-{i}")
    prefs(float=True); sh("wm size 1968x2184"); time.sleep(3); open_field(); shot("noi-man-mo"); sh("wm size 1080x2520"); time.sleep(3)


def docked():
    """Hạ bàn phím sát đáy, ở màn gập và màn mở, rồi trở lại như cũ."""
    for tag, w, h in (("hep", 1080, 2520), ("rong", 1968, 2184)):
        sh(f"wm size {w}x{h}"); time.sleep(3)
        for v in (0, 1, 0):
            prefs(dock=v); open_field(); time.sleep(1); shot(f"day-{tag}-{v}")
            print(tag, v, [l.strip() for l in sh("dumpsys window InputMethod | grep -iE 'captionBar|navigationBars'").splitlines()][:6], flush=True)
            k = Keys(w, h, 420, 42 if v else None)
            k.clear(); k.tap("duocdwj "); time.sleep(.6)
            check(f"{tag} vị trí {v} gõ được", text().lower(), "được ")
            k.tap("\n"); time.sleep(.4); check(f"{tag} vị trí {v} phím Enter", text().lower(), "được \n"); shot(f"day-{tag}-{v}-go")
    sh("wm size 1080x2520"); time.sleep(3)


def sizes(only=()):
    """Kéo cỡ bàn phím ở màn hẹp, màn mở chia đôi, màn mở liền và khi nổi. Đọc cỡ đã lưu trong prefs."""
    def saved(key):
        m = re.search(rf'name="{key}"(?: value="([^"]*)"|>([^<]*)<)', sh(f"run-as {PKG} sh -c 'cat shared_prefs/*.xml'"))
        return None if m is None else m.group(1) or m.group(2)

    def drag(x1, y1, x2, y2):
        sh(f"input swipe {int(x1)} {int(y1)} {int(x2)} {int(y2)} 700"); time.sleep(1.2)

    def button(name):
        """Nút trong cửa sổ bàn phím: uiautomator thường không thấy cửa sổ này nên trả về None."""
        n = next((m for m in nodes(1) if (m.get("content-desc") or "").startswith(name)), None)
        return None if n is None else center(n)

    d = 420 / 160
    for tag, w, h, screen in (("hep", 1080, 2520, "Closed"), ("rong", 1968, 2184, "Open")):
        for mode in (("",) if tag == "hep" else ("chia", "lien")):
            name = f"{tag}{mode}"
            if only and name not in only:
                continue
            sh(f"wm size {w}x{h}"); time.sleep(3)
            prefs(layoutOpen=1 if mode == "lien" else 0); open_field(); color = ground(f"co-{name}-nen")
            k = Keys(w, h, 420); k.clear()
            bar = int(k.top - k.row / 2 + 4 * d / 2.7125 - 22 * d)
            x, y = k.pos[","]
            sh(f"input swipe {x} {y} {x} {y} 700"); time.sleep(1); shot(f"co-{name}-0-thanh")
            sh(f"input tap {int(w * 3.5 / 6.145)} {bar}"); time.sleep(1.5); shot(f"co-{name}-1-khung")
            top = k.top - k.row * .55
            drag(w * .25, top + 12 * d, w * .25, top - 500); shot(f"co-{name}-2-cao")
            tall = int(saved(f"sizeRow{screen}") or 0); check(f"{name} kéo cao", tall, lambda v: v > 700)
            # Phím đã chạm mức cao nhất thì mép trên thấp hơn chỗ thả tay, nên tính lại từ cỡ đã lưu.
            foot = h - (170 if tag == "rong" else 145) / 2.7125 * d
            drag(w * .25, foot - tall * d / 10 * 5 + 20 / 2.7125 * d + 12 * d, w * .25, h); shot(f"co-{name}-3-mong")
            low = int(saved(f"sizeRow{screen}") or 0); check(f"{name} kéo mỏng hết cỡ", low, lambda v: 376 <= v <= 380)  # điểm ảnh làm tròn xuống
            foot = h - (170 if tag == "rong" else 145) / 2.7125 * d
            drag(w * .25, foot - 80 * d, w * .25, foot - 80 * d - 300); shot(f"co-{name}-4-nang")
            check(f"{name} nâng lên", int(saved(f"sizeLift{screen}") or 0), lambda v: 105 <= v <= 123)
            drag(w * .25, foot - 80 * d - 300, w * .25, h - 20); check(f"{name} hạ xuống hết", saved(f"sizeLift{screen}"), "0")
            if mode:
                key = f"sizeEdge{screen}" + ("Split" if mode == "chia" else "Full")
                e = [513, 3753, 6247, 9487] if mode == "chia" else [0, 10000]
                mid = foot - 5 * 38 * d * .5
                drag(max(w * e[0] / 10000, 7 * d), mid, w * .1, mid); shot(f"co-{name}-5-mep")
                got = [int(v) for v in (saved(key) or "0").split(",")]
                check(f"{name} dời mép trái", got, lambda v: len(v) == len(e) and v[0] > e[0] + 300 and all(abs(i - j) <= 3 for i, j in zip(v[1:], e[1:])))
                if mode == "chia":
                    drag(w * .75, foot - 40 * d, w * .75 - 100, foot - 40 * d); shot(f"co-{name}-6-nua-phai")
                    now = [int(v) for v in saved(key).split(",")]
                    check("dời nửa phải, nửa trái đứng yên", now, lambda v: v[:2] == got[:2] and v[2] < got[2] and v[3] - v[2] == got[3] - got[2])
            keep = (saved(f"sizeRow{screen}"), saved(f"sizeLift{screen}"))
            other = (1968, 2184) if tag == "hep" else (1080, 2520)
            sh("wm size %dx%d" % other); time.sleep(6)
            check(f"{name} đổi màn khi đang chỉnh vẫn hiện bàn phím", ime_drawn(f"co-{name}-7-gap", color), True)
            # Lớp chỉnh cỡ còn mở thì các chạm này không ra chữ.
            k = Keys(*other, 420); k.clear(); k.tap("tieengs "); time.sleep(.6)
            check(f"{name} đổi màn xong đã đóng lớp và gõ được", text().lower(), "tiếng ")
            check(f"{name} đổi màn vẫn giữ cỡ đã kéo", (saved(f"sizeRow{screen}"), saved(f"sizeLift{screen}")), keep)
            sh(f"wm size {w}x{h}"); time.sleep(6)
            check(f"{name} về màn cũ vẫn hiện bàn phím", ime_drawn(f"co-{name}-8-ve", color), True)
    sh("wm size 1080x2520"); time.sleep(3)


def film(name, seconds, act):
    """Quay màn hình trong lúc làm [act], vì hiệu ứng ngắn hơn thời gian chụp một ảnh."""
    rec = subprocess.Popen(["adb", "shell", f"screenrecord --bit-rate 16000000 --time-limit {seconds} /sdcard/{name}.mp4"])
    time.sleep(1.5)
    act()
    rec.wait(timeout=60); time.sleep(1)
    subprocess.run(["adb", "pull", f"/sdcard/{name}.mp4", f"{OUT}/{name}.mp4"], capture_output=True)


def xoa(phan=""):
    """Kéo ⌫ xóa từ có dấu cách phía sau: quay chậm để soi từng khung, rồi gõ và chạm con trỏ giữa lúc chữ đang tan."""
    w = 1080
    k = Keys(w, 2520, 420)
    x, y = k.pos["<"]

    def ready(slow):
        sh("settings put global animator_duration_scale 1"); open_field(); k.clear(); k.tap("hoom nay trowif ddepj quas ")
        sh(f"settings put global animator_duration_scale {slow}"); time.sleep(1)

    def erase(far):
        sh(f"input swipe {x} {y} {int(x - w * far)} {y} {int(far * 1400)}")

    # Chia hai phần để chạy cùng lúc trên hai máy ảo.
    for name, far, slow in (("xoa-1-that", .16, 1), ("xoa-1-cham", .16, 6), ("xoa-3-cham", .3, 6)) if phan != "go" else ():
        ready(slow)
        film(name, 20, lambda: (time.sleep(4), erase(far)))
        check(f"{name} mất chữ cuối", text().strip(), lambda t: t.startswith("Hôm") and not t.endswith("quá"))
    if phan == "phim":
        sh("settings put global animator_duration_scale 1")
        return
    # Gõ ngay khi chữ còn đang tan.
    ready(6)
    film("xoa-go-ngay", 22, lambda: (time.sleep(4), erase(.16), k.tap("vui qua")))
    check("gõ giữa lúc chữ đang tan", text(), lambda t: t.lower().startswith("hôm nay trời") and t.lower().rstrip().endswith("vui qua") and "quá" not in t)
    # Xóa liên tiếp khi hiệu ứng trước chưa xong.
    ready(6); erase(.16); erase(.16)
    check("xóa tiếp giữa lúc chữ đang tan", text().strip(), lambda t: t.startswith("Hôm") and "đẹp" not in t)
    # Chạm vào đầu ô nhập, ngay dưới lớp hiệu ứng.
    ready(10); sh("logcat -c"); spot = list(map(int, re.findall(r"\d+", field().get("bounds")))); erase(.16); sh(f"input tap {spot[0] + 55} {(spot[1] + spot[3]) // 2}"); time.sleep(.5); k.tap("a"); time.sleep(.5); shot("xoa-cham-con-tro")
    check("chạm con trỏ giữa lúc chữ đang tan", text(), lambda t: not t.startswith("Hôm nay") and "nay" in t)
    check("không bị chặn chạm", [l for l in sh("logcat -d").splitlines() if "ntrusted touch" in l], [])
    sh("settings put global animator_duration_scale 1")


def vuot():
    """Vuốt trái trên phím chữ xóa một từ theo ngón tay, vuốt phải lấy lại. Gõ thường không được vuốt nhầm."""
    k = Keys(1080, 2520, 420)
    lx, ly = k.pos["k"]; rx, ry = k.pos["s"]
    slow = lambda n: sh(f"settings put global animator_duration_scale {n}")

    def left(ms=220, way=330):
        sh(f"input swipe {lx} {ly} {lx - way} {ly} {ms}")

    def right(ms=220, way=330):
        sh(f"input swipe {rx} {ry} {rx + way} {ry} {ms}")

    def ready(words="hoom nay trowif ddepj quas "):
        slow(1); open_field(); k.clear(); k.tap(words); time.sleep(.5)

    ready(); left(); time.sleep(1)
    check("vuốt trái xóa một từ", text(), "Hôm nay trời đẹp ")
    right(); time.sleep(1.5)
    check("vuốt phải lấy lại", text(), "Hôm nay trời đẹp quá ")
    left(); time.sleep(.5); left(); time.sleep(1)
    check("vuốt trái hai lần", text(), "Hôm nay trời ")
    right(); time.sleep(1.5); right(); time.sleep(1.5)
    check("vuốt phải hai lần", text(), "Hôm nay trời đẹp quá ")
    right(); time.sleep(1)
    check("hết từ để lấy lại thì không đổi", text(), "Hôm nay trời đẹp quá ")
    # Vuốt phải rồi kéo về trước khi nhấc tay: chưa lấy lại, và từ vẫn còn để lấy lần sau.
    left(); time.sleep(1)
    sh(f"input motionevent DOWN {rx} {ry};" + ";".join(f"input motionevent MOVE {rx + 60 * i} {ry}" for i in (1, 2, 3, 4, 5, 3, 1, 0)) + f";input motionevent UP {rx} {ry}"); time.sleep(1.5)
    check("vuốt phải rồi kéo về thì chưa lấy lại", text(), "Hôm nay trời đẹp ")
    right(); time.sleep(1.5)
    check("sau đó vẫn lấy lại được", text(), "Hôm nay trời đẹp quá ")
    # Từ nằm giữa câu, bên phải còn chữ.
    for _ in range(4):
        sh("input keyevent 21")
    time.sleep(.5); left(); time.sleep(1)
    check("xóa giữa câu", text(), "Hôm nay trời quá ")
    right(); time.sleep(1.5)
    check("lấy lại giữa câu", text(), "Hôm nay trời đẹp quá ")
    sh("input keyevent 123"); time.sleep(.5)
    # Kéo tới rồi kéo về trong cùng một cú chạm.
    sh(f"input motionevent DOWN {lx} {ly};" + ";".join(f"input motionevent MOVE {lx - 60 * i} {ly}" for i in (1, 2, 3, 4, 5, 3, 1, 0)) + f";input motionevent UP {lx} {ly}"); time.sleep(1.5)
    check("kéo về chỗ cũ thì giữ nguyên", text(), "Hôm nay trời đẹp quá ")
    ready("tooi ddang vieets"); left(); time.sleep(1)
    check("xóa từ đang gõ dở", text(), "Tôi đang ")
    right(); time.sleep(1.5)
    check("lấy lại từ đang gõ dở", text(), "Tôi đang viết")
    ready(); left(); k.tap("vui"); time.sleep(1)
    check("gõ ngay sau khi vuốt", text(), "Hôm nay trời đẹp vui")
    ready(); left(); right(120); k.tap("vui"); time.sleep(1.5)
    check("gõ ngay sau khi lấy lại", text(), lambda t: t.lower().replace(" ", "") == "hômnaytrờiđẹpquávui")
    # Ngón tay trượt nhẹ khi gõ vẫn là gõ phím.
    ready("tooi ")
    for c in "ddang":
        x, y = k.pos[c]; sh(f"input swipe {x} {y} {x - 60} {y + 8} 70")
    time.sleep(.6)
    check("trượt nhẹ vẫn ra chữ", text(), "Tôi đang")


def den():
    """Chọn đoạn đã sao chép: hình thu lại kiểu thần đèn rồi chữ hiện đúng chỗ con trỏ."""
    k = Keys(1080, 2520, 420)
    d = 420 / 160
    y = int(k.top - k.row / 2 + 10 * d / 2.7125 - 4 * d / 2.7125 - 23 * d)
    slow = lambda n: sh(f"settings put global animator_duration_scale {n}")
    open_field(); copy_all(k, "mai gawpj nhes "); k.clear(); time.sleep(.5)
    pick = lambda: sh(f"input tap {int(50 * d)} {y}")
    pick(); time.sleep(1.2)
    check("chạm viên thì dán", text().lower().strip(), "mai gặp nhé")
    k.clear(); pick(); k.tap("vui"); time.sleep(1)
    check("gõ ngay khi hình còn bay", text().lower().replace(" ", ""), "maigặpnhévui")
    k.clear(); pick(); pick(); time.sleep(1.2)
    check("chạm hai lần dán hai lần", text().lower().count("mai gặp nhé"), 2)


def huong_dan(tat=False):
    """Lớp hướng dẫn lần đầu trên bàn phím thật: làm đúng mới qua bước, bấm × là bỏ hẳn."""
    k = Keys(1080, 2520, 420)
    d = 420 / 160
    y = int(k.top - k.row / 2 + 10 * d / 2.7125 - 4 * d / 2.7125 - 23 * d)

    def number(key):
        m = re.search(rf'name="{key}" value="(\d+)"', sh(f"run-as {PKG} sh -c 'cat shared_prefs/*.xml'"))
        return int(m.group(1)) if m else 0
    at = lambda: number("coachStep")
    done = lambda: number("coach")

    def begin():
        prefs(coach=0); restart()
        sh(f"am start -W -n {PKG}/vn.labansung.Settings")
        # Thẻ hướng dẫn mở xong thì đặt sẵn câu mẫu vào ô gõ thử.
        wait(lambda: text().strip() == "Hôm nay trời đẹp quá", 25); time.sleep(1.5)

    def wait(ok, seconds=12):
        end = time.time() + seconds
        while time.time() < end:
            if ok():
                return True
            time.sleep(.4)
        return False

    def swipe(c, dx, dy, ms=260):
        x, y0 = k.pos[c]; sh(f"input swipe {x} {y0} {x + dx} {y0 + dy} {ms}")

    def step(i, name, act):
        wait(lambda: at() == i)
        check(f"tới bước {i + 1} {name}", at(), i)
        time.sleep(2.2); shot(f"hd-{i + 1}-{name}")
        act(); time.sleep(.5); shot(f"hd-{i + 1}-{name}-xong")
        # Máy ảo khựng thì cú vuốt có lúc thành giữ phím, làm lại như người dùng.
        for lan in (1, 2):
            if i == 11 or wait(lambda: at() != i, 4):
                break
            print(f"  bước {i + 1} làm lại lần {lan}", flush=True); shot(f"hd-{i + 1}-{name}-lai-{lan}")
            if name == "con-tro":
                sh(f"input tap 985 {int(k.top - 143 * d)}"); time.sleep(1)
            act(); time.sleep(.5)

    if tat:
        begin(); shot("hd-truoc-khi-tat")
        sh(f"input tap {int(1080 - 36 * d)} {int(k.top - 73 * d)}"); wait(lambda: done() > 1); time.sleep(.5); shot("hd-tat")
        check("bấm × thì thôi cho tới bản sau", done(), lambda v: v > 1)
        restart(); open_field(); time.sleep(1); shot("hd-mo-lai")
        k.clear(); k.tap("oke"); time.sleep(.5)
        check("mở lại không hiện hướng dẫn", (done() > 1, text().strip().lower()), (True, "oke"))
        sh("wm size 1968x2184"); time.sleep(3); begin(); time.sleep(2); shot("hd-man-rong")
        sh("wm size 1080x2520")
        return
    begin()
    k.tap("a"); time.sleep(1.5)
    check("làm sai thì không qua bước", at(), 0)
    step(0, "xoa", lambda: swipe("k", -330, 0))
    step(1, "lay-lai", lambda: swipe("s", 330, 0))
    step(2, "keo-xoa", lambda: swipe("<", -330, 0))

    took = []

    def flick():
        # Thử lần lượt các phím vì từ gợi ý đổi theo dữ liệu.
        for c in "tlcknmhdvbgqrsa":
            if at() != 3:
                break
            swipe(c, 0, -120, 160); time.sleep(.3)
            t = text()
            if re.match(r"Hôm nay \w{2,}", t):
                took.append(t); break
            time.sleep(1)
    step(3, "goi-y", flick)
    check("lấy được từ gợi ý thật", took[:1], lambda t: len(t) == 1)
    step(4, "con-tro", lambda: swipe(" ", -300, 0, 220))
    step(5, "ky-hieu", lambda: swipe("t", 0, 190))
    ny = int(k.pos["q"][1] - k.row)
    step(6, "emoji", lambda: sh(f"input swipe 900 {ny} 300 {ny} 260"))
    step(7, "ve-phim", lambda: sh(f"input swipe 200 {k.pos['g'][1]} 900 {k.pos['g'][1]} 260"))
    step(8, "goi-thanh", lambda: sh(f"input swipe 540 {ny} 540 {ny - 190} 200"))
    step(9, "dan", lambda: sh(f"input tap {int(70 * d)} {int(y - 96 * d)}"))
    step(10, "goi-dien", lambda: sh(f"input tap {int(24 * d)} {int(y - 96 * d)}"))

    def tinh():
        sh(f"input tap {int((15 + 105 * 3.5) / 1080 * 1080)} {ny}"); time.sleep(1); shot("hd-12-ket-qua")
        sh(f"input tap 400 {int(y - 96 * d)}")
    step(11, "lam-toan", tinh)
    wait(lambda: done() > 1); time.sleep(.5); shot("hd-het")
    check("học hết thì đánh dấu xong", done(), lambda v: v > 1)
    k.tap("xin chafo "); time.sleep(.6)
    check("sau hướng dẫn gõ bình thường", text().strip().lower(), "xin chào")


def kinh(what):
    """Kính lỏng: kéo cỡ, kéo khung nổi và lật trang nhiều lần, tiến trình bàn phím không được chết."""
    d = 420 / 160
    pid = lambda: sh(f"pidof {PKG}").strip()
    mem = lambda: re.findall(r"(Native Heap|Graphics|TOTAL PSS):\s+(\d+)", sh(f"dumpsys meminfo {PKG}"))

    def go(x1, y1, x2, y2, ms):
        sh(f"input swipe {int(x1)} {int(y1)} {int(x2)} {int(y2)} {ms}")

    if what == "nut":
        # Đặt tay lên từng nút của thanh công cụ rồi kéo: thanh này nằm ngoài khung phím.
        for i in range(6):
            prefs(skin=2); open_field(); k = Keys(1080, 2520, 420); before = pid()
            x, y = k.pos[","]; bar = int(k.top - k.row / 2 + 4 * d / 2.7125 - 22 * d)
            time.sleep(1.5); shot("kinh-nut-truoc-thanh")
            for _ in range(5):
                go(x, y, x, y, 900); time.sleep(1.5); shot(f"kinh-nut-thanh-{i}")
                if risen("kinh-nut-truoc-thanh", f"kinh-nut-thanh-{i}", bar):
                    break
            check(f"thanh công cụ đã mở {i + 1}", risen("kinh-nut-truoc-thanh", f"kinh-nut-thanh-{i}", bar), True)
            at = 1080 * (i + .5) / 6.145
            go(at, bar, at + (260 if i < 3 else -260), bar + 10, 600); time.sleep(1); shot(f"kinh-nut-{i}")
            check(f"kéo trên nút {i + 1} của thanh công cụ", pid() == before and before != "", True)
        return
    for style in ((0, 1) if what == "co" else (0, 2)):
        prefs(skin=2, glassStyle=style, float=what == "noi"); open_field()
        k = Keys(1080, 2520, 420); before = pid(); print("  bộ nhớ trước", mem(), flush=True); shot(f"kinh-{what}-{style}-0")
        if what == "co":
            x, y = k.pos[","]; bar = int(k.top - k.row / 2 + 4 * d / 2.7125 - 22 * d)
            go(x, y, x, y, 700); time.sleep(1.5); sh(f"input tap {int(1080 * 3.5 / 6.145)} {bar}"); time.sleep(2); shot(f"kinh-co-{style}-khung")
            top = k.top - k.row * .55 + 12 * d
            for i in range(4):
                go(270, top, 270, top - 420, 1500); time.sleep(.6); go(270, top - 400, 270, top + 60, 1500); time.sleep(.6)
                go(270, 2200, 270, 1900, 1200); time.sleep(.6); go(270, 1900, 270, 2300, 1200); time.sleep(.6)
                if pid() != before:
                    break
        elif what == "noi":
            go(540, 1490, 540, 100, 1500); time.sleep(1); shot(f"kinh-noi-{style}-tren")
            for i in range(5):
                go(540, 130, 500, 2400, 1500); time.sleep(.6); go(540, 1700, 600, 60, 1500); time.sleep(.6)
                if pid() != before:
                    break
        else:
            ny = int(k.pos["q"][1] - k.row)
            for i in range(6):
                go(900, ny, 200, ny, 500); time.sleep(1); go(200, k.pos["g"][1], 950, k.pos["g"][1], 500); time.sleep(1)
                if pid() != before:
                    break
        shot(f"kinh-{what}-{style}-sau"); print("  bộ nhớ sau", mem(), flush=True)
        check(f"kính {style} kéo {what}: tiến trình còn sống", pid() == before and before != "", True)


EFFECTS = {3: "phat-sang", 4: "gon-song", 5: "hat-sang", 6: "vien-neon", 9: "phao-hoa", 10: "trai-tim", 11: "bong-bong", 12: "canh-hoa", 13: "tia-dien", 14: "giot-muc", 15: "vet-sang", 16: "lan-phim", 17: "bong-tuyet", 18: "dom-lua"}


def hieu_ung(which):
    """Chụp từng hiệu ứng ở nhiều nấc, máy chạy chậm 12 lần."""
    k = Keys(1080, 2520, 420); x, y = k.pos["g"]
    for i in which:
        prefs(press=i); open_field(); k.clear(); sh("settings put global animator_duration_scale 12"); time.sleep(1)
        sh(f"input tap {x} {y}")
        for n in range(6):
            shot(f"hu-{EFFECTS[i]}-{n}")
        check(f"{EFFECTS[i]} vẫn ra chữ", text().lower(), "g")
        sh("settings put global animator_duration_scale 1")


def berry2():
    """Berry kiểu thanh kim loại: hình, chạm mép phím nới rộng, giữ phím ra số."""
    d = 420 / 160; row = round(159 * d / 2.7125); base = 2520 - int(48 * d) - row // 2; u = 108
    at = lambda r, c: (int(c * u), base - row * (3 - r))
    tap = lambda r, c: (sh("input tap %d %d" % at(r, c)), time.sleep(.15))
    prefs(skin=1); open_field(); sh("input keycombination 113 29; input keyevent KEYCODE_DEL"); time.sleep(.6); shot("b2-gap")
    tap(1, .15); tap(1, 9.85); time.sleep(.5)
    check("chạm mép phím A và L", text().lower(), "al")
    sh("input keycombination 113 29; input keyevent KEYCODE_DEL"); time.sleep(.5)
    sh("input swipe %d %d %d %d 700" % (at(0, .5) * 2)); time.sleep(.5)
    check("giữ Q ra số 1", text(), "1")
    sh("input keycombination 113 29; input keyevent KEYCODE_DEL"); time.sleep(.5)
    for r, c in ((2, 3), (0, 7.5), (2, 7), (3, 5)):  # x i n cách
        tap(r, c)
    time.sleep(1); shot("b2-goi-y"); check("gõ được chữ", text().lower().strip(), "xin")
    tap(2, .7); time.sleep(.5); shot("b2-shift")
    tap(3, .7); time.sleep(1); shot("b2-ky-hieu"); tap(3, .7); time.sleep(.6)
    sh("wm size 1968x2184"); time.sleep(3); open_field(); time.sleep(1); shot("b2-mo")
    sh("wm size 1080x2520"); time.sleep(3)
    prefs(skin=1, berryDigits=True); open_field(); time.sleep(1); shot("b2-hang-so")
    prefs(skin=1, float=True); open_field(); time.sleep(1); shot("b2-noi")
    prefs(skin=1); sh(f"am start -W -n {PKG}/vn.labansung.Settings --es page theme"); time.sleep(3); shot("b2-cai-dat")
    for i in range(3):
        sh("input swipe 500 1900 500 900 300"); time.sleep(1.2); shot(f"b2-cai-dat-{i + 1}")


def cai_dat():
    """Menu cài đặt mới: mở hết các trang, nghe thử mọi âm phím, đổi giao diện ngay ở trang đầu."""
    sh("logcat -c"); prefs(skin=2); settings_pages("moi")
    sh(f"am start -W --activity-clear-task -n {PKG}/vn.labansung.Settings --es page feel"); time.sleep(2)
    for name in ("Cạch cạch kiểu iPhone", "Đàn piano", "Vịt quạc quạc", "Tiếng rắm", "Gỗ nhẹ"):
        n = next((n for n in nodes() if n.get("text") == name), None)
        check(f"thấy âm {name}", n is not None, True)
        if n is not None:
            sh("input tap %d %d" % center(n)); time.sleep(1.2)
    shot("am-phim"); sh("input keyevent 4"); time.sleep(1)
    for i in range(3):
        sh(f"am start -W --activity-clear-task -n {PKG}/vn.labansung.Settings --es page keys"); time.sleep(1.5); shot(f"hieu-ung-{i}"); sh("input swipe 500 1900 500 900 300"); time.sleep(.8)
    sh("cmd uimode night yes"); time.sleep(2); restart(); sh(f"am start -W -n {PKG}/vn.labansung.Settings"); time.sleep(3); shot("dau-toi")
    sh("cmd uimode night no"); time.sleep(1); sh("wm size 1968x2184"); time.sleep(3); shot("dau-rong")
    sh("wm size 1080x2520"); time.sleep(2)
    for kind, name in ((11, "piano"), (13, "ram")):
        prefs(skin=2, keySounds=True, keySound=kind); open_field(); Keys(1080, 2520, 420).tap("xin chafo "); time.sleep(1)
        check(f"gõ được khi bật tiếng {name}", "Xin chào" in text(), True)
    bad = sh("logcat -d -b crash")
    check("không văng ứng dụng", "vn.labansung" in str(bad), False)


def toan():
    """Gõ phép tính là hiện kết quả, chạm thì chèn; và thẻ mời học ở ứng dụng khác."""
    k = Keys(1080, 2520, 420); d = 420 / 160; ny = int(k.pos["q"][1] - k.row); y = bar_y(k)
    num = lambda c: sh(f"input tap {int(15 + 105 * ('1234567890'.index(c) + .5))} {ny}")
    open_field(); k.clear(); num("2"); num("5"); time.sleep(.3)
    sh(f"input tap {k.pos['mode'][0]} {k.pos['mode'][1]}"); time.sleep(.8); shot("toan-ky-hieu")
    sh(f"input tap {int(15 + 105 * 7.5)} {k.pos['a'][1]}"); time.sleep(.4)  # dấu *
    sh(f"input tap {k.pos['mode'][0]} {k.pos['mode'][1]}"); time.sleep(.8)
    num("4"); time.sleep(.8); shot("toan-hien")
    # Xóa số 4 thì kết quả cũ phải cất, chạm vào chỗ đó không được chèn gì.
    k.tap("<"); time.sleep(1.5); shot("toan-xoa"); sh(f"input tap 400 {y}"); time.sleep(.8)
    check("xóa bớt số thì không chèn kết quả cũ", text(), lambda t: "100" not in t and "=" not in t)
    # Cú chạm vừa rồi rơi vào thẻ Hướng dẫn của trang đầu, mở lại ô gõ cho sạch.
    prefs(skin=0); open_field(); k.clear(); num("2"); num("5"); time.sleep(.3)
    sh(f"input tap {k.pos['mode'][0]} {k.pos['mode'][1]}"); time.sleep(.8)
    sh(f"input tap {int(15 + 105 * 7.5)} {k.pos['a'][1]}"); time.sleep(.4)
    sh(f"input tap {k.pos['mode'][0]} {k.pos['mode'][1]}"); time.sleep(.8)
    num("4"); time.sleep(.8); sh(f"input tap 400 {y}"); time.sleep(.8); shot("toan-chen")
    check("25*4 chạm kết quả", text(), lambda t: t in ("25*4=100", "25×4=100"))
    prefs(coach=0); restart(); sh("am start -W -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact"); time.sleep(4)
    for _ in range(6):
        n = field()
        if n is not None: break
        time.sleep(2)
    if n is not None:
        cx, cy = center(n); sh(f"input tap {cx} {cy}"); time.sleep(2); shot("moi-hoc")
        sh(f"input tap {int(1080 - 110 * d)} {int(k.top - k.row / 2 - 26 * d)}"); 
        for _ in range(12):
            time.sleep(2)
            if "vn.labansung.Settings" in sh("dumpsys activity activities | grep -i resumed"): break
        time.sleep(4); shot("moi-hoc-tap-thu")
        check("bấm Tập thử thì mở hướng dẫn", "vn.labansung.Settings" in sh("dumpsys activity activities | grep -i resumed"), True)


def muot():
    """So thời gian vẽ khi hàng phím được giữ sẵn hình và khi vẽ lại từng phím. Chạy xen kẽ để công bằng."""
    k = Keys(1080, 2520, 420)
    for turn in range(2):
        for skin in (0, 2):
            for flag in (False, True):
                prefs(skin=skin, rowLayer=flag, press=3); open_field(); k.clear(); k.tap("hoom nay "); time.sleep(.5)
                sh(f"dumpsys gfxinfo {PKG} reset"); a = time.time()
                k.tap("trowif ddepj ", 0); x, y = k.pos["k"]; sh(f"input swipe {x} {y} {x - 330} {y} 400"); time.sleep(2)
                g = sh(f"dumpsys gfxinfo {PKG}")
                pick = lambda s: (re.search(s + r":? *(\S+)", g) or [0, "?"])[1]
                print("MƯỢT", "kính" if skin else "thường", "giữ hình" if flag else "vẽ lại", "khung", pick("Total frames rendered"), "p50", pick("50th percentile"), "p90", pick("90th percentile"), "gpu50", pick("50th gpu percentile"), "gpu90", pick("90th gpu percentile"), flush=True)
                results.append((True, f"mượt {'kính' if skin else 'thường'} {'giữ hình' if flag else 'vẽ lại'} lần {turn + 1}", " ".join(pick(s) for s in ("Total frames rendered", "50th percentile", "90th percentile", "50th gpu percentile", "90th gpu percentile"))))
    built = [int(v) for v in re.findall(r"Dựng phím: (\d+) us", sh("logcat -d -s Zenboard:D"))]
    results.append((True, "dựng phím us", sorted(built)))


def hinh_vuot():
    """Giữ ngón tay ở từng nấc rồi chụp, vì máy ảo không đủ nhanh để quay phim."""
    k = Keys(1080, 2520, 420)
    open_field(); k.clear(); k.tap("hoom nay trowif ddepj quas "); time.sleep(.5)
    for name, c, way in (("trai", "k", -1), ("phai", "s", 1)):
        if way > 0:
            # Từ đã xóa chỉ giữ 20 giây nên xóa lại ngay trước khi thử lấy lại.
            open_field(); k.clear(); k.tap("hoom nay trowif ddepj quas "); time.sleep(.5)
            x, y = k.pos["k"]; sh(f"input swipe {x} {y} {x - 330} {y} 220"); time.sleep(1)
        x, y = k.pos[c]
        sh(f"input motionevent DOWN {x} {y}; input motionevent MOVE {x + way * 45} {y}"); time.sleep(.3)
        for px in (105, 140, 200, 280, 380, 460):
            sh(f"input motionevent MOVE {x + way * px} {y}"); time.sleep(1); shot(f"hinh-{name}-{px}")
        if way > 0:
            sh(f"input motionevent MOVE {x + 150} {y}"); time.sleep(1); shot("hinh-phai-ve-150")
            sh(f"input motionevent MOVE {x + 200} {y}"); time.sleep(.6)
        sh(f"input motionevent UP {x + way * 200} {y}")
        for i in range(3):
            shot(f"hinh-{name}-tha-{i}")
        time.sleep(3); shot(f"hinh-{name}-xong")
        check(f"xong lượt {name}", text(), "Hôm nay trời đẹp " + ("" if way < 0 else "quá "))
    sh("cmd uimode night yes"); time.sleep(2)
    open_field(); k.clear(); k.tap("hoom nay trowif ddepj quas "); time.sleep(.5)
    x, y = k.pos["k"]; sh(f"input swipe {x} {y} {x - 330} {y} 220"); time.sleep(1)
    x, y = k.pos["s"]
    sh(f"input motionevent DOWN {x} {y}; input motionevent MOVE {x + 45} {y}"); time.sleep(.3)
    for px in (105, 260):
        sh(f"input motionevent MOVE {x + px} {y}"); time.sleep(1); shot(f"hinh-toi-{px}")
    sh(f"input motionevent UP {x + 260} {y}"); time.sleep(3); shot("hinh-toi-xong")
    check("lấy lại ở nền tối", text(), "Hôm nay trời đẹp quá ")
    sh("cmd uimode night no")


def risen(one, two, y):
    """Dải ngang ở [y] có đổi hẳn giữa hai ảnh không, tức một thanh đã hiện hoặc đã ẩn."""
    from PIL import Image, ImageChops
    cut = lambda n: Image.open(f"{OUT}/{n}.png").convert("L").crop((0, y - 30, 1080, y + 30))
    diff = ImageChops.difference(cut(one), cut(two)).histogram()
    return sum(diff[12:]) > .25 * sum(diff)


def settled(one, two, y, tries=6):
    """Như [risen] nhưng máy ảo chậm thì chụp lại [two] thêm vài lần."""
    for _ in range(tries):
        if risen(one, two, y): return True
        time.sleep(1); shot(two)
    return False


def bar_y(k):
    d = 420 / 160
    return int(k.top - k.row / 2 + 10 * d / 2.7125 - 4 * d / 2.7125 - 23 * d)


def hinh_den():
    """Thần đèn chạy chậm: vòi phải rơi vào giữa đoạn sắp hiện ra, cả khi đoạn dài hai dòng."""
    k = Keys(1080, 2520, 420)
    d = 420 / 160
    for name, words in (("ngan", "mai gawpj nhes "), ("dai", "chieeuf nay minhf ddi hocj veef rooif ghes nhaf banj chowi nhes ")):
        sh("settings put global animator_duration_scale 1")
        open_field(); copy_all(k, words); want = "hôm nay " + CLIP[name]; k.clear(); k.tap("hoom nay "); time.sleep(.5)
        sh("settings put global animator_duration_scale 5"); time.sleep(.5)
        sh(f"input tap {int(50 * d)} {bar_y(k)}")
        for i in range(12):
            shot(f"hinh-den-{name}-{i:02}")
        sh("settings put global animator_duration_scale 1"); time.sleep(1); shot(f"hinh-den-{name}-xong")
        check(f"dán {name} khi hiệu ứng chậm", text().lower().strip(), want)


CLIP = {"ngan": "mai gặp nhé", "dai": "chiều nay mình đi học về rồi ghé nhà bạn chơi nhé"}


def thanh():
    """Vuốt lên từ hàng số gọi thanh dán, kéo xuống thì ẩn, cả khi thanh đã đóng trước đó."""
    k = Keys(1080, 2520, 420)
    d = 420 / 160
    y = bar_y(k); nx, ny = 540, int(k.pos["q"][1] - k.row)
    up = lambda: sh(f"input swipe {nx} {ny} {nx} {ny - 190} 200")
    down = lambda: sh(f"input swipe {nx} {ny} {nx + 5} {ny + 190} 200")
    open_field(); copy_all(k, "mai gawpj nhes "); k.clear(); time.sleep(1); shot("thanh-hien")
    down(); time.sleep(1.5); shot("thanh-an")
    check("kéo xuống trên hàng số thì ẩn", settled("thanh-hien", "thanh-an", y), True)
    check("kéo xuống không gõ ra số", text() in ("", "Gõ thử ở đây"), True)
    up(); shot("thanh-dang-len"); time.sleep(1.5); shot("thanh-goi")
    check("vuốt lên thì hiện lại", settled("thanh-an", "thanh-goi", y), True)
    sh(f"input motionevent DOWN 700 {y - 20}; input motionevent MOVE 700 {y}; input motionevent MOVE 700 {y + 30}; input motionevent MOVE 700 {y + 60}"); time.sleep(.5); shot("thanh-keo-nua")
    sh(f"input motionevent MOVE 700 {y}; input motionevent UP 700 {y}"); time.sleep(1.2); shot("thanh-tra-lai")
    check("kéo nửa chừng rồi trả lại thì thanh còn", settled("thanh-an", "thanh-tra-lai", y), True)
    sh(f"input tap {int(50 * d)} {y}"); time.sleep(1.5)
    check("dán từ thanh vừa gọi", text().lower().strip(), "mai gặp nhé")
    k.clear(); sh(f"input swipe 700 {y - 30} 700 {y + 110} 220"); time.sleep(1.5); shot("thanh-keo-an")
    check("kéo ngay trên thanh thì ẩn", settled("thanh-goi", "thanh-keo-an", y), True)
    down(); time.sleep(1); shot("thanh-ky-hieu"); k.tap("q"); time.sleep(.5)
    check("thanh đang ẩn thì kéo xuống vẫn mở ký hiệu", text().lower(), lambda t: len(t) == 1 and t != "q")
    open_field(); k.clear(); sh(f"input tap {nx} {ny}"); time.sleep(.6)
    check("chạm số vẫn ra số", text(), lambda t: len(t) == 1 and t.isdigit())
    k.clear(); up(); time.sleep(1.5); shot("thanh-goi-sau")
    check("mở lại ô nhập vẫn gọi được", settled("thanh-an", "thanh-goi-sau", y), True)


def goi():
    """Số điện thoại có nút gọi, email có nút soạn; chạm vào chữ thì dán."""
    k = Keys(1080, 2520, 420)
    d = 420 / 160
    y = bar_y(k); nx, ny = 540, int(k.pos["q"][1] - k.row)
    seen = lambda what: what in sh("logcat -d -s ActivityTaskManager:I")

    def copy(s):
        open_field(); k.clear(); sh(f"input text '{s}'"); time.sleep(.6)
        sh("input keycombination 113 29"); time.sleep(.3); sh("input keycombination 113 31"); time.sleep(.9)
        sh("input keyevent 123"); k.clear(); time.sleep(.8)

    copy("0901234567"); shot("goi-so")
    sh(f"input tap {int(100 * d)} {y}"); time.sleep(1.2)
    check("chạm vào số thì dán", text(), "0901234567")
    sh(f"input tap {int(24 * d)} {y}"); time.sleep(3); shot("goi-hoi-quyen")
    check("lần đầu thì hỏi quyền", "GrantPermissionsActivity" in sh("dumpsys activity activities"), True)
    sh("input keyevent 4"); time.sleep(1); sh(f"pm grant {PKG} android.permission.CALL_PHONE")
    open_field(); k.clear(); sh(f"input swipe {nx} {ny} {nx} {ny - 190} 200"); time.sleep(1.5); shot("goi-lai")
    sh("logcat -c"); sh(f"input swipe {int(24 * d)} {y - 20} {int(24 * d)} {y + 60} 20"); time.sleep(1.5); shot("goi-luot")
    check("lướt nhanh trên nút gọi thì không gọi", seen("act=android.intent.action.CALL "), False)
    sh(f"input swipe {nx} {ny} {nx} {ny - 190} 200"); time.sleep(1.5)
    sh(f"input tap {int(24 * d)} {y}"); time.sleep(4); shot("goi-dang-goi")
    check("có quyền thì gọi luôn", seen("act=android.intent.action.CALL "), True)
    sh("input keyevent 6"); time.sleep(1); sh("input keyevent 3")
    copy("an123@gmail.com"); shot("goi-thu")
    sh(f"input tap {int(100 * d)} {y}"); time.sleep(1.2)
    check("chạm vào email thì dán", text(), "an123@gmail.com")
    sh(f"input tap {int(24 * d)} {y}"); time.sleep(4); shot("goi-soan")
    check("nút thư mở trang soạn", seen("act=android.intent.action.SENDTO "), True)


def moi():
    """Bản 0.9.6: vuốt xuống mở ký tự đặc biệt, chữ tan biến, Mời Zen cafe."""
    w = 1080
    k = Keys(w, 2520, 420)
    open_field(); k.clear()
    k.tap("xin chafo ")
    check("gõ xin chào", text(), "Xin chào ")

    def down(c):
        x, y = k.pos[c]
        sh(f"input swipe {x} {y} {x} {int(y + k.row)} 180")
        time.sleep(1)

    for c in "qgmp":
        open_field(); k.clear(); shot(f"moi-1-{c}-truoc")
        down(c)
        shot(f"moi-1-{c}-lan-1")
        # Hàng trên của trang đầu là số hoặc dấu, chạm vào không được ra chữ cái.
        k.tap("q"); time.sleep(.5)
        check(f"vuốt xuống ở {c} ra ký tự đặc biệt", text().strip(), lambda t: len(t) == 1 and not t.isalpha())
    open_field(); k.clear()
    for i in range(1, 4):
        down("g"); shot(f"moi-1-vong-{i}")

    open_field(); k.clear(); k.tap("hoom nay trowif ddepj quas ")
    x, y = k.pos["<"]

    def erase():
        sh(f"input motionevent DOWN {x} {y};" + ";".join(f"input motionevent MOVE {int(x - w * .04 * i)} {y}" for i in range(1, 13)))
        shot("moi-2-dang-keo")
        sh(f"input motionevent UP {int(x - w * .48)} {y}")

    before = text()
    film("moi-2-tan-chu", 9, erase)
    check("kéo phím xóa làm mất chữ", text().strip(), lambda t: len(t) < len(before.strip()))
    shot("moi-2-sau")
    # Xóa đúng một từ có dấu cách phía sau, tốc độ thường rồi chậm bốn lần để soi từng khung.
    for name, slow in (("moi-2-mot-tu", 1), ("moi-2-mot-tu-cham", 4)):
        open_field(); k.clear(); k.tap("hoom nay trowif ddepj quas "); sh(f"settings put global animator_duration_scale {slow}"); time.sleep(.5)
        film(name, 9 if slow > 1 else 5, lambda: sh(f"input swipe {x} {y} {int(x - w * .16)} {y} 500"))
        check(f"{name} chỉ mất từ cuối", text().strip(), lambda t: t.startswith("Hôm nay trời") and not t.endswith("quá"))
    sh("settings put global animator_duration_scale 1")

    sh(f"am start -W -n {PKG}/vn.labansung.Settings --activity-clear-task --es page about"); time.sleep(3)
    n = None
    for i in range(8):
        n = next((n for n in nodes() if "cà phê" in (n.get("text", "") + n.get("content-desc", "")).lower()), None)
        if n is not None:
            break
        sh("input swipe 500 1900 500 1000 300"); time.sleep(1)
    shot("moi-3-gioi-thieu")
    check("thấy mục Mời Zen cafe", n is not None, True)
    if n is not None:
        shot("moi-3-cafe-muc")
        cx, cy = center(n); sh(f"input tap {cx} {cy}"); time.sleep(2.5); shot("moi-3-cafe-mo")
        seen = " | ".join(m.get("text", "") for m in nodes() if m.get("text"))
        check("cafe có số tài khoản", seen, lambda t: "35333333333" in t.replace(" ", ""))
        copy = next((m for m in nodes() if m.get("text") == "Chép STK"), None)
        if copy is not None:
            cx, cy = center(copy); sh(f"input tap {cx} {cy}"); time.sleep(.6); shot("moi-3-cafe-chep")


def restart():
    """Tắt hẳn ứng dụng. Android bỏ chọn bàn phím bị tắt nên phải chọn lại."""
    sh(f"am force-stop {PKG}"); time.sleep(1)
    for _ in range(8):
        sh(f"ime enable {PKG}/vn.labansung.Board"); sh(f"ime set {PKG}/vn.labansung.Board"); time.sleep(1)
        if PKG in sh("settings get secure default_input_method"):
            break


def open_field():
    restart()
    sh(f"am start -W -n {PKG}/vn.labansung.Settings")
    time.sleep(1.5)
    n = None
    for _ in range(12):
        n = field()
        if n is not None:
            break
        shot("khong-thay-o-nhap")
        # Hộp thoại "không phản hồi" của máy ảo khi vừa khởi động.
        wait = next((m for m in nodes() if m.get("text") in ("Wait", "Close app")), None)
        if wait is not None:
            x, y = center(wait); sh(f"input tap {x} {y}")
        elif PKG not in sh("dumpsys activity activities | grep -m1 ResumedActivity"):
            # Máy ảo vừa khởi động có lúc trả về màn hình chính, mở lại.
            sh(f"am start -W -n {PKG}/vn.labansung.Settings")
        time.sleep(3)
    x, y = center(n)
    sh(f"input tap {x} {y}")
    time.sleep(2)


def suite(tag, w, h, dpi):
    k = Keys(w, h, dpi)
    open_field()
    shot(f"{tag}-0-mo")
    k.clear()
    k.tap("xin chafo ")
    check(f"{tag} gõ xin chào", text(), "Xin chào ")
    k.clear(); k.tap("dd")
    shot(f"{tag}-1-dd")
    check(f"{tag} dd ra đ", text().lower(), "đ")
    k.clear(); k.tap("ddc")
    x, y = k.pos[" "]
    sh(f"input tap {x} {y}")
    shot(f"{tag}-2-sua")
    check(f"{tag} ddc sửa thành được", text().lower(), "được ")
    k.clear(); k.tap("tooi khoong ")
    time.sleep(.6)
    shot(f"{tag}-3-goiy")
    for keys, want in (("doio ", "dôi "), ("vietj ", "việt "), ("dduocwj ", "được "), ("thaysa ", "thấy ")):
        k.clear(); k.tap(keys)
        check(f"{tag} gõ {keys.strip()}", text().lower(), want)
    k.clear(); k.tap("tieengs"); k.tap("<"); time.sleep(.3)
    check(f"{tag} xóa một chữ cái", text().lower(), "tiến")
    k.clear(); k.tap("toi "); k.tap("<"); time.sleep(.3); k.tap("s"); time.sleep(.3)
    check(f"{tag} thêm dấu vào chữ đã viết", text().lower(), "tói")
    k.clear(); k.tap("ddi nhaaju "); k.clear(); k.tap("ddi ")
    time.sleep(.6)
    shot(f"{tag}-6-thoi-quen")
    k.flick("n", f"{tag}-7-vuot-len")
    shot(f"{tag}-8-sau-vuot")
    check(f"{tag} thói quen đi nhậu", text().lower(), lambda t: t.startswith("đi nhậu "))
    k.clear()
    page(k, w, .85, .35, k.top, f"{tag}-9a-sang-emoji")
    shot(f"{tag}-9-emoji")
    sh(f"input tap {int(w * .2)} {int(k.top + k.row * 1.6)}"); time.sleep(.5)
    check(f"{tag} chọn emoji", text(), lambda t: any(ord(c) > 0x2600 for c in t))
    page(k, w, .2, .7, int(k.top + k.row * 2), f"{tag}-9b-ve-phim")
    shot(f"{tag}-10-quay-lai")
    k.clear()
    return k


def touch_box():
    """Hình bao vùng chạm của bàn phím theo hệ thống, None nếu không có."""
    m = re.findall(r"touchable ?[Rr]egion=SkRegion\((.*?)\)\s*(?:\n|$|[a-z])", sh("dumpsys window InputMethod"))
    r = [tuple(map(int, t)) for s in m for t in re.findall(r"\((\d+),(\d+),(\d+),(\d+)\)", s)]
    return (min(t[0] for t in r), min(t[1] for t in r), max(t[2] for t in r), max(t[3] for t in r)) if r else None


def picture(name):
    from PIL import Image
    shot(name)
    return Image.open(f"{OUT}/{name}.png").convert("RGB")


def ground(name):
    """Màu nền bàn phím, lấy lúc chắc chắn nó đang hiện, để mọi bộ giao diện một màu đều dùng được."""
    import collections
    im = picture(name)
    dots = collections.Counter(im.crop(touch_box()).resize((200, 100), 0).getdata())
    return next(p for p, _ in dots.most_common() if min(p) < 250)


def ime_drawn(name, color):
    """Bàn phím thật sự có trên ảnh chụp. mInputShown vẫn đúng khi cửa sổ trong suốt nên không đủ để kết luận."""
    im = picture(name)
    w, h = im.size
    box = touch_box() or (0, int(h * .7), w, h)
    dots = list(im.crop(box).resize((200, 100), 0).getdata())
    share = sum(max(abs(a - b) for a, b in zip(p, color)) <= 3 for p in dots) / len(dots)
    return ime_seen(0) and share > .1


def ime_seen(h):
    """Bàn phím đang hiện, theo trạng thái của hệ thống; không phụ thuộc màu nền hay bộ giao diện."""
    return "mInputShown=true" in sh("dumpsys input_method")


def folds():
    """Gập mở nhiều lần khi bàn phím đang hiện."""
    k = Keys(1080, 2520, 420)
    open_field(); k.clear(); k.tap("xin"); time.sleep(1)
    color = ground("gap-nen")
    check("trước khi gập có bàn phím", ime_drawn("gap-truoc", color), True)
    for i in range(6):
        size = "1968x2184" if i % 2 == 0 else "1080x2520"
        sh(f"wm size {size}"); time.sleep(6)
        ok = ime_drawn(f"gap-{i}", color)
        check(f"lần {i + 1} ({size}) bàn phím còn hiện", ok, True)
        if not ok:
            # Mở lại để lần sau vẫn thử được.
            n = field()
            for _ in range(3):
                if n is not None:
                    break
                time.sleep(.6)
                n = field()
            if n is None:
                shot(f"gap-missing-field-{i}")
                open_field()
            else:
                x, y = center(n)
                sh(f"input tap {x} {y}")
            time.sleep(2)
    sh("wm size 1080x2520")


def quay(name, seconds):
    subprocess.run(["adb", "shell", f"screenrecord --time-limit {seconds} --bit-rate 16000000 /sdcard/{name}.mp4"], timeout=seconds + 60)
    subprocess.run(["adb", "pull", f"/sdcard/{name}.mp4", f"{OUT}/{name}.mp4"], capture_output=True)


def giong_kieu(style):
    """Quay một kiểu chữ hiện ra khi nói (0 Dòng sáng, 1 Nét sáng, 2 tắt)."""
    sh(f"pm grant {PKG} android.permission.RECORD_AUDIO")
    k = Keys(1080, 2520, 420)
    prefs(caps=True, voiceStyle=style)
    # Máy ảo vẽ chậm nên kéo hiệu ứng dài gấp 5, mới đủ khung để soi.
    sh("settings put global animator_duration_scale 5")
    subprocess.run(["adb", "push", "too/giong/thu.wav", "/data/local/tmp/thu.wav"], capture_output=True)
    sh(f"chmod 644 /data/local/tmp/thu.wav; run-as {PKG} cp /data/local/tmp/thu.wav files/thu.wav", True)
    open_field(); k.clear()
    x, y = k.pos["mode"]
    sh(f"input swipe {x} {y} {x} {y} 650")
    quay(f"giong-kieu-{style}", 40)
    sh("settings put global animator_duration_scale 1")
    shot(f"giong-kieu-{style}")
    check("nói ra chữ", text(), lambda s: len(s) > 30)
    check("không sập", sh("logcat -d -b crash | grep -c vn.labansung"), "0")


def an_goi_y():
    """Ẩn từ gợi ý mà vẫn tự sửa: cùng một chữ sai, chỉ khác chỗ hiện gợi ý."""
    k = Keys(1080, 2520, 420); got = []
    for place in (1, 0, 3):
        prefs(hintPlace=place); open_field(); k.clear(); k.tap("khoong bieet nguwif"); time.sleep(1.2); shot(f"goi-y-{place}")
        k.tap(" "); time.sleep(.8); got.append(text()); shot(f"goi-y-{place}-sau")
    print(got)
    check("ẩn gợi ý vẫn tự sửa như khi hiện", got[2], got[0])
    check("chữ sai đã được sửa", got[2].lower(), lambda t: t.strip() != "không biêt ngừi")
    check("không sập", sh("logcat -d -b crash | grep -c vn.labansung"), "0")


def mic_vang():
    """Quay vệt vàng trên hình micro, cả giao diện sáng và kính."""
    for skin in (0, 2):
        prefs(skin=skin); open_field(); time.sleep(1)
        quay(f"mic-vang-{skin}", 15)
    check("không sập", sh("logcat -d -b crash | grep -c vn.labansung"), "0")


def giong():
    """Bộ nghe chạy trong bàn phím: phát một tệp tiếng thay micro rồi xem chữ hiện dần."""
    sh(f"pm grant {PKG} android.permission.RECORD_AUDIO")
    k = Keys(1080, 2520, 420)
    prefs(caps=True)
    subprocess.run(["adb", "push", "too/giong/thu.wav", "/data/local/tmp/thu.wav"], capture_output=True)
    sh(f"chmod 644 /data/local/tmp/thu.wav; run-as {PKG} cp /data/local/tmp/thu.wav files/thu.wav", True)
    open_field(); k.clear()
    x, y = k.pos["mode"]
    sh(f"input swipe {x} {y} {x} {y} 650")
    # Quay lại để xem từng khung của dòng sáng.
    film = subprocess.Popen(["adb", "shell", "screenrecord --time-limit 25 --bit-rate 16000000 /sdcard/giong.mp4"])
    for i in range(10):
        time.sleep(1.2); shot(f"giong-{i}")
    film.wait(timeout=60)
    subprocess.run(["adb", "pull", "/sdcard/giong.mp4", f"{OUT}/giong.mp4"], capture_output=True)
    # Máy ảo không có AVX nên chép chậm: chờ tới khi micro tự tắt vì im lặng (có dòng "Chép" trong nhật ký).
    ended = lambda: "tiếng hết" in sh("logcat -d -s Zenboard:*")
    said = ""
    for i in range(30):
        if ended():
            break
        shot(f"giong-cho-{i:02}"); time.sleep(3)
    check("im lặng thì micro tự tắt", ended(), True)
    time.sleep(1); said = text(); shot("giong-tu-tat")
    words = lambda s: re.findall(r"\w+", s.lower())
    check("nói ra chữ", said, lambda s: len(set(words(s)) & set(words(GIONG))) >= .8 * len(set(words(GIONG))))
    n = text(); check("im lặng thì giữ nguyên chữ", n.strip(), said.strip())
    sh("input tap 540 2080"); time.sleep(5); shot("giong-lai")
    sh("input tap 540 2080"); time.sleep(6); shot("giong-dung")
    check("dừng giữa câu vẫn chép nốt", text(), lambda s: len(s) > len(said) + 8)
    sh("input tap 150 2360"); time.sleep(1); shot("giong-ve-phim")
    check("không sập", sh("logcat -d -b crash | grep -c vn.labansung"), "0")
    print(sh("logcat -d -s Zenboard:* | grep -v 'phím'"))
    print(sh(f"dumpsys meminfo {PKG} | grep -E 'TOTAL|Native Heap|mmap'"))


GIONG = "Châu Âu là lục địa tương đối nhỏ nhưng có nhiều quốc gia độc lập. Thông thường, việc đi qua nhiều quốc gia đồng nghĩa với việc phải xin thị thực và xét hộ chiếu nhiều lần."


def main():
    subprocess.run(["adb", "install", "-r", sys.argv[1]], check=True)
    ime = f"{PKG}/vn.labansung.Board"
    for _ in range(20):
        sh(f"ime enable {ime}"); sh(f"ime set {ime}"); time.sleep(2)
        # Máy ảo mới bật có lúc tự đổi về bàn phím sẵn có, nên đặt lại tới khi giữ được.
        for _ in range(6):
            time.sleep(2)
            if ime in sh("settings get secure default_input_method"): break
            sh(f"ime enable {ime}"); sh(f"ime set {ime}")
        if PKG in sh("settings get secure default_input_method"):
            break
    else:
        sys.exit("Không chọn được bàn phím Zenboard")
    sh("settings put secure show_ime_with_hard_keyboard 1")
    print(sh("settings get secure default_input_method"), sh("getprop ro.build.version.release"))
    sh("wm size 1080x2520; wm density 420"); time.sleep(3)
    sh("settings put global hide_error_dialogs 1")
    sh("logcat -c")
    prefs()  # lần mở đầu tiên hiện phần hướng dẫn che ô gõ thử
    try:
        if sys.argv[2:] == ["giao-dien"]:
            return looks()
        if sys.argv[2:3] in (["xoa"], ["xoa-phim"], ["xoa-go"]):
            return xoa(sys.argv[2][4:])
        if sys.argv[2:] == ["giong"]:
            return giong()
        if sys.argv[2:3] and sys.argv[2].startswith("giong-kieu-"):
            return giong_kieu(int(sys.argv[2].split("-")[2]))
        if sys.argv[2:] == ["an-goi-y"]:
            return an_goi_y()
        if sys.argv[2:] == ["mic-vang"]:
            return mic_vang()
        if sys.argv[2:] == ["vuot"]:
            return vuot()
        if sys.argv[2:3] and sys.argv[2].startswith("kinh-"):
            return kinh(sys.argv[2].split("-")[1])
        if sys.argv[2:] == ["thanh"]:
            return thanh()
        if sys.argv[2:] == ["goi"]:
            return goi()
        if sys.argv[2:] == ["huong-dan-tat"]:
            return huong_dan(True)
        if sys.argv[2:] == ["huong-dan"]:
            return huong_dan()
        if sys.argv[2:] == ["hinh-vuot"]:
            return hinh_vuot()
        if sys.argv[2:] == ["hinh-den"]:
            return hinh_den()
        if sys.argv[2:3] == ["hieu-ung-1"]:
            return hieu_ung((9, 10, 11, 12, 13))
        if sys.argv[2:3] == ["hieu-ung-2"]:
            return hieu_ung((14, 15, 16, 17, 18))
        if sys.argv[2:3] == ["berry2"]:
            return berry2()
        if sys.argv[2:3] == ["cai-dat"]:
            return cai_dat()
        if sys.argv[2:3] == ["toan"]:
            return toan()
        if sys.argv[2:3] == ["muot"]:
            return muot()
        if sys.argv[2:] == ["den"]:
            return den()
        if sys.argv[2:] == ["moi"]:
            moi(); return clips("hep", 1080, Keys(1080, 2520, 420), 420)
        if sys.argv[2:] == ["hoc"]:
            return learns()
        if sys.argv[2:] == ["an-so"]:
            return no_digits()
        if sys.argv[2:] == ["nut"]:
            return buttons()
        if sys.argv[2:] == ["tien-ich"]:
            tools(); return docked()
        if sys.argv[2:3] == ["co"]:
            return sizes(sys.argv[3:])  # thêm hep, rongchia hoặc ronglien để chỉ chạy một phần
        if sys.argv[2:] == ["gap-mo"]:
            return folds()
        if sys.argv[2:] == ["web"]:
            return web(Keys(1080, 2520, 420))
        k = suite("hep", 1080, 2520, 420)
        clips("hep", 1080, k, 420)
        settings_pages("hep")
        sh("cmd uimode night yes"); time.sleep(2)
        settings_pages("toi"); open_field(); Keys(1080, 2520, 420).tap("xin"); time.sleep(.5); shot("toi-phim")
        sh("cmd uimode night no"); time.sleep(2)
        sh("input keyevent 3"); time.sleep(1); sh("input swipe 540 2000 540 600 200"); time.sleep(2); shot("icon")
        sh("wm size 1968x2184"); time.sleep(3)
        clips("rong", 1968, suite("rong", 1968, 2184, 420), 420)
        sh("wm size 1080x2520"); time.sleep(3)
        web(Keys(1080, 2520, 420))
    finally:
        log = sh("logcat -d")
        open(f"{OUT}/logcat.txt", "w").write(log)
        open(f"{OUT}/gfxinfo.txt", "w").write(sh(f"dumpsys gfxinfo {PKG}"))
        crash = [l for l in log.splitlines() if f"Process: {PKG}" in l]
        check("không crash", crash, [])
        # Máy ảo yếu nên chỉ ghi lại, không tính là hỏng.
        print("ĐỨNG HÌNH:", [l for l in log.splitlines() if f"ANR in {PKG}" in l], flush=True)
        with open(f"{OUT}/ket-qua.txt", "w") as f:
            for ok, name, got in results:
                f.write(f"{'ĐẠT ' if ok else 'HỎNG'} {name}: {got!r}\n")
        bad = sum(not r[0] for r in results)
        print(f"{len(results)} mục, {bad} hỏng")
        if bad and sys.exc_info()[0] is None:
            raise SystemExit(1)


def web(k):
    """Ô thường và ô mật khẩu trên trang web trong Chrome. Trang do chính máy chạy thử phục vụ."""
    import http.server, threading

    class Page(http.server.BaseHTTPRequestHandler):
        def do_GET(self):
            self.send_response(200); self.send_header("Content-Type", "text/html"); self.end_headers()
            self.wfile.write(b"<meta name=viewport content='width=device-width'><p><input style='font-size:24px'><p><input type=password style='font-size:24px'>")

        def log_message(self, *a):
            pass

    server = http.server.HTTPServer(("127.0.0.1", 8123), Page)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    # Chrome trên máy ảo có thể mất vài giây mới gắn bàn phím vào ô vừa chạm.
    def wait_ime():
        for _ in range(24):
            if "mInputShown=true" in sh("dumpsys input_method"):
                return
            time.sleep(.5)
    sh("echo 'chrome --disable-fre --no-first-run --no-default-browser-check' > /data/local/tmp/chrome-command-line")
    sh("am set-debug-app --persistent com.android.chrome")
    sh("settings put secure show_ime_with_hard_keyboard 1")
    sh("am start -W -a android.intent.action.VIEW -d http://10.0.2.2:8123/ com.android.chrome"); time.sleep(8)
    boxes = []
    for i in range(8):
        all_nodes = nodes()
        boxes = [n for n in all_nodes if n.get("class") == "android.widget.EditText" and not n.get("resource-id", "").endswith("url_bar")]
        if len(boxes) >= 2:
            break
        # Màn chào của Chrome.
        skip = next((n for n in all_nodes if re.search(r"without an account|no thanks|not now|got it|accept|continue", n.get("text", ""), re.I)), None)
        if skip is not None:
            x, y = center(skip); sh(f"input tap {x} {y}")
        time.sleep(3)
    shot("web-0")
    if len(boxes) < 2:
        print("CHƯA THỬ trình duyệt:", [n.get("text") for n in all_nodes if n.get("text")][:20])
        return
    x, y = center(boxes[0])
    sh(f"input tap {x} {y}"); time.sleep(1); wait_ime()
    k.clear(); k.tap("tieengs vie"); time.sleep(.6)
    shot("web-1-goiy")
    check("trình duyệt có dấu", text().lower(), lambda t: t.startswith("tiếng vi"))
    x, y = center(boxes[1])
    sh(f"input tap {x} {y}"); time.sleep(1); wait_ime()
    k.tap("abc"); time.sleep(.5)
    shot("web-2-mat-khau")


main()
