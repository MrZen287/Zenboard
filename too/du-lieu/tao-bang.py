#!/usr/bin/env python3
"""Tạo bảng từ cho Zenboard từ các nguồn được phép phát tán lại.

Cách chạy: tao-bang.py <thư mục nguồn> <thư mục ra> [cau-thuong.txt]
Thư mục nguồn chứa bản sao của:
  corpus.viwiki                    undertheseanlp/corpus.viwiki (Wikipedia tiếng Việt, CC BY-SA)
  everyday-english-conversations   lin-says/everyday-english-conversations (CC BY 4.0, cột tiếng Việt)
  TALPCo                           matbahasa/TALPCo (CC BY 4.0)
  cv                               common-voice/common-voice, server/data/vi (câu CC0)
  vi_50k.txt                       hermitdave/FrequencyWords (nội dung CC BY-SA 4.0)
  noi.txt                          câu nói thật do loc-phu-de.py lọc ra (YODAS2 và Tatoeba, CC BY)
cau-thuong.txt là câu trò chuyện viết riêng cho Zenboard. Cần numpy.
"""
import collections as C, csv, glob, itertools, math, os, re, sys, unicodedata as U
import numpy as np

SRC, OUT = sys.argv[1], sys.argv[2]
MINE = sys.argv[3] if len(sys.argv) > 3 else os.path.join(os.path.dirname(os.path.abspath(__file__)), 'cau-thuong.txt')
PAIRS = [('anh', 'em'), ('em', 'anh'), ('mình', 'bạn'), ('tôi', 'bạn'), ('em', 'chị')]
W = dict(mine=12, swap=float(os.environ.get('SWAP', 1)), talk=4, voice=2, wiki=float(os.environ.get('WIKI', .12)))
# Câu nói thật: phụ đề người viết, phụ đề tự động (nửa giống trò chuyện và nửa còn lại), Tatoeba.
SPOKEN = dict(tay=float(os.environ.get('TAY', .6)), máy=float(os.environ.get('MAY', .2)), xa=float(os.environ.get('XA', .05)), tato=float(os.environ.get('TATO', 4)))
DAMP = float(os.environ.get('DAMP', .9))
# Phần của câu nói thật trong tần suất từ đơn.
SHARE = float(os.environ.get('SHARE', .3))
SCALE = float(os.environ.get('SCALE', 2))
# Mục nào giúp ít hơn chừng này thì bỏ, để bảng không phình.
CUT2, CUT3 = float(os.environ.get('CUT2', 2)), float(os.environ.get('CUT3', 12))

HEADS = 'b c ch d đ g gh gi h k kh l m n ng ngh nh p ph qu r s t th tr v x'.split() + ['']
RIMES = ('a ac ach ai am an ang anh ao ap at au ay ă ăc ăm ăn ăng ăp ăt â âc âm ân âng âp ât âu ây e ec em en eng eo ep et '
         'ê êch êm ên ênh êp êt êu i ia ich iêc iêm iên iêng iêp iêt iêu im in inh ip it iu o oa oac oach oai oam oan oang oanh oao oap oat oay '
         'oăc oăm oăn oăng oăt oc oe oen oeo oet oi om on ong ooc oong op ot ô ôc ôi ôm ôn ông ôp ôt ơ ơi ơm ơn ơp ơt u ua uân uâng uât uây uc uê uêch uênh '
         'uơ ui um un ung uôc uôi uôm uôn uông uôt up ut uy uya uych uyên uyêt uynh uyt uyn uyu ư ưa ưc ưi ưng ươc ươi ươm ươn ương ươp ươt ươu ưt ưu ưm ưn y yêm yên yêng yêt yêu').split()
TONES = {'\u0301', '\u0300', '\u0309', '\u0303', '\u0323'}


def split_tone(w):
    d = U.normalize('NFD', w)
    t = [c for c in d if c in TONES]
    return U.normalize('NFC', ''.join(c for c in d if c not in TONES)), t


def valid(w):
    base, t = split_tone(w)
    if len(t) > 1: return False
    for h in HEADS:
        if not base.startswith(h): continue
        r = base[len(h):]
        if h == 'gi' and (r == '' or 'i' + r in RIMES): return True
        if h == 'qu':
            r2 = [r, 'o' + r, 'u' + r]
            ok = any(x in RIMES for x in r2) and r != ''
        else: ok = r in RIMES
        if not ok: continue
        soft = r[:1] in ('e', 'ê', 'i', 'y')
        if h in ('c', 'g', 'ng') and soft: continue
        if h in ('k', 'gh', 'ngh') and not soft: continue
        if h == '' and r in ('oeo', 'uya'): continue
        if re.search(r'(c|ch|p|t)$', r) and (not t or t[0] not in ('\u0301', '\u0323')): continue
        return True
    return False


MARKED = set('ăâêôơư')


def norm(w):
    """Đặt lại dấu thanh đúng chỗ, theo kiểu hòa, thúy: hoà, qúa, tòan thành hòa, quá, toàn."""
    base, t = split_tone(w)
    if len(t) != 1: return w
    i = 2 if base[:2] in ('qu', 'gi') and len(base) > 2 and base[2] in 'aăâeêioôơuưy' else 0
    while i < len(base) and base[i] not in 'aăâeêioôơuưy': i += 1
    j = i
    while j < len(base) and base[j] in 'aăâeêioôơuưy': j += 1
    v = base[i:j]
    if not v: return w
    marked = [k for k, c in enumerate(v) if c in MARKED]
    if marked: k = marked[-1]
    elif j < len(base): k = len(v) - 1
    else: k = 1 if len(v) == 3 else 0
    return U.normalize('NFC', base[:i + k] + U.normalize('NFD', v[k]) + t[0] + base[i + k + 1:])


LOAN = ('taxi virus video radio tivi internet chip web gen oxy axit golf guitar yoga logic visa alô email facebook zalo '
        'youtube google laptop wifi app menu game show clip fan like share live chat bot top hot sale shop size pin sim tablet '
        'karaoke pizza sandwich coca pepsi bar pub club gym spa tour resort homestay jean vest blog').split()


def plain(w): return ''.join(c for c in U.normalize('NFD', w) if not U.combining(c)).replace('đ', 'd')


# Âm tiết có nghĩa nhưng quá hiếm trong nguồn, thêm tay để không bị coi là gõ sai.
RARE = set('''cựa đỗi cứa tời vạ cỏn đui ngắc đớp chọt chỏ gí nhẩy trằn ặc bỡn xị hắng tửng bươm quạu nhẹp tươm đụt gâu trợt ùm ghiền cưu ngộp sồn lài tòi vèo khú khắm chùng véo đãy chình trơi lỏm còm soạng chững toác mòi xỉnh kháu mớm xồm rởm vọc xừ vói
cạm lơn háy nuột thẫm chậc giãi hén tọng rúm loàn đú lẹo ém dởm mạp trẹo quơ xập tó nịch choạng nhéo bẳn cón ọe trỏng sòm bìu nhẹm sổng ruỗng quăn dộng tẹt nhố ngợ bốp thịch tút kều rỏ nẫng ét lấm bọng bép giề khẩm trùn sộp loạng gòa mồn xộc mưng chơ nhò phởn nũng lưa kiếu ngoạc
bơn thọt xèng nọt dằng cữ nhặng sún uông khoắng khịt dá thăn ẹp ọp bòi tiễu chạc đờm nhén táy ưỡn trê thuồng nựng khoắt thè khấc bệch rỏi nhín ngoạm thừ thụi mụt điếng ẹo oẳn chìu lói xầm đễnh choảng khỉnh ỉn dứng tạch quọ nguệch rần đìa quạng vẳng nhụa giụa triêu nhùi thếch làu nhón dúi nạy mót chọ nhúa đũng xắp hượm suyển
vưởng giậm giộp chẹt dẹo dửng gôm giập ngoằng dồ gảy vâm bâu dũa trôn ngoéo quờ quắp cửng khị hự quắn rạ tói bợn lém nhăm đẵng nhụi sù ục dòi ngẫn trố hụ hục lọn ình cỡm phơ ngậy ngoẻo trôm chành tễnh lèm rặt phỗng phổng đáu sỗ nùi hỉu cẫng oằn nhít sùm nhửng khúm rày bẹn khù nhách lụm dúm nhíu đởn bẵng bệt loăng xệch xoát tễ nghễ phòi sõi sột sễ cỡn hênh
dọ đỏm khều khênh quặn lẵng bèm đỏng thỏm ồng cời lẽn nhảnh lườm lúm giói xịch chử léc bĩu uỵch ngụp nhốn bụ sơm ngòm ịch mệ mởn mẩm khìn khụ ròm õng hẫng mừ khẩy nhoét đợ trĩnh đước muôi xái đòng chắm trè thũng giầm soạt nả hoắt xố dụi nghịu lòn thút bậu đứ nhoẹt lớ huơ bỡ đoàng đừ híp xoàm sằng côm rỉnh rủng bươn bẽn mếch rọt chụt xòm trồ kịt nhoài toàng ngoắt măn bươi hùi rướm quịt
xỏa đệp chặp vọp thụp độp phọng hoác phắt hóp tọt chẹp nghẻo gường tợ ngụa ủn loằng vùa ẳng cơi róng phấp phớ liến nguẩy chò trổng tòm chầy khảng òi sấn xớt vối hếch trâng dỏng nố ngàu gạn gằn hỏn nhướng ghè thoắng khẻ hằm hảng móm gườm mọp đún liện khụy bẽo ỉu xỡ gậm ọc gặng đẹt nhẳng ịt hoằn huých xục nhẩu ngoác khướu bậm quạch khàng nỡm nình xoẹt téc phệt võng vúc dạc trụa ngoải bĩ sệ lẹm quéo bổi ụt mươn chím
chóa đoảng ngẩm ọi nghễnh ngãng xiền lịa hếu ỏng nứa chỏng xăn giào choẹt trỗ sụa hụp xoàn ríu thuổng sồ bứng tỉm dúa ngứ xùi nạnh thõng giếng giềng giêng giết giệp nguẫy khuỷu ngoáy ngoạy loáng thoáng loạch xoạch quềnh quàng khệ nệ hì hụi lẩy bẩy rón rén ngúng nguẩy lóng ngóng lúng túng lủng lẳng'''.split())


TOKEN = re.compile(r"[^\W\d_]+|\d+|[^\w\s]")


def sources():
    for l in open(MINE, encoding='utf8'):
        yield 'mine', l
        # Cùng một câu nhưng đổi cách xưng hô.
        if re.search(r'\b(tao|mày)\b', l):
            for me, you in PAIRS: yield 'swap', re.sub(r'\bmày\b', you, re.sub(r'\btao\b', me, l))
    for r in csv.DictReader(open(glob.glob(SRC + '/everyday-*/data/lines.csv')[0], encoding='utf8')): yield 'talk', r['vi']
    for l in open(SRC + '/TALPCo/vie/data_vie.txt', encoding='utf8'): yield 'talk', l.split('\t', 1)[-1]
    for l in open(SRC + '/cv/server/data/vi/sentence-collector.txt', encoding='utf8'): yield 'voice', l
    seen = set()
    for f in sorted(glob.glob(SRC + '/corpus.viwiki/viwiki/*.txt')):
        for l in open(f, encoding='utf8', errors='ignore'):
            if len(l) < 60 or l.startswith('=') or l in seen: continue
            seen.add(l)
            yield 'wiki', l


uni, case = {k: C.Counter() for k in W}, C.defaultdict(C.Counter)
bi, tri, bcase = {k: C.Counter() for k in W}, {k: C.Counter() for k in W}, C.defaultdict(C.Counter)
seen, last = C.Counter(), C.Counter()
cache = {}
for kind, line in sources():
    a = b = ''
    first = True
    for t in TOKEN.findall(U.normalize('NFC', line)):
        if not t[0].isalpha():
            if b: last[b] += 1
            a = b = ''; first = t in '.?!:"-'
            continue
        w = cache.get(t)
        if w is None:
            w = norm(t.lower()); w = cache[t] = w if valid(w) else ''
        if not w: a = b = ''; first = False; continue
        uni[kind][w] += 1; seen[w] += 1
        if not first: case[w][t[0].isupper()] += 1
        if b:
            bi[kind][b, w] += 1
            if not first: bcase[b, w][t[0].isupper()] += 1
        if a: tri[kind][a, b, w] += 1
        a, b = b, w; first = False
    if b: last[b] += 1


def total(parts, damp):
    out = C.Counter()
    for k, c in parts.items():
        for x, n in c.items(): out[x] += W[k] * (n ** damp if k == 'wiki' else n)
    return out


clean = C.Counter()
for k in ('mine', 'talk', 'voice'): clean.update(uni[k])
uni_wiki = uni['wiki']
uni1, bi, tri = total(uni, 1), total(bi, .9), total(tri, .85)
freq = C.Counter()
for l in open(SRC + '/vi_50k.txt', encoding='utf8'):
    w, n = l.split()
    w = norm(U.normalize('NFC', w))
    if valid(w): freq[w] += int(n)
r = sum(uni1.values()) / sum(freq.values())
uni = {w: .3 * uni1[w] + .7 * freq[w] * r for w in set(uni1) | set(freq) if seen[w] >= 3 or freq[w] >= 40 or uni1[w] >= 4 or w in RARE}
for w in RARE:
    if w not in uni and valid(w): uni[w] = .3
# Bỏ lỗi chính tả và chữ nước ngoài lẫn trong nguồn: hiếm hơn hẳn chữ cùng họ, hoặc là từ tiếng Anh không gặp trong văn nói.
ENGLISH = set(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/assets/en-common.txt'), encoding='utf8').read().split())
SWAP = {'\u0309': '\u0303', '\u0303': '\u0309'}
best = C.defaultdict(float)
for w, n in uni.items(): best[plain(w)] = max(best[plain(w)], n)


# Chữ có nghĩa nhưng hiếm, dễ bị nhầm là lỗi của chữ cùng họ.
KEEP = set('''sỉ đả lã kẽ gả giã tã mả vảy vẩy nhảm lảm lẫm hão sảo lể đễ rã rả thãi lủ củng quẫy giãy giẫy rỉ rĩ chõ nỏ nhõ dề dở dỡ gỡ mỡ mở lở lỡ nở nỡ ngỏ ngõ
bẩm bẫm cẩn chẩn sẩm sẫm lẩm lẫm đẫm nhẫn nhẩn vẩn vẫn xẻ sẻ tẻ trẻ trẽ kẻ nhẽ khẽ lẽ mẽ vẽ vẻ hẻm đỉa đĩa nghĩa mỉa khỉa rỉa sĩ mĩ chỉ trĩ trỉ vĩ vỉ kỉ kĩ hỉ hĩ nỉ nhĩ thỉ thủi thũi lũi lủi
củi cũi đủi hủi mủi mũi tủi ngủi bủn sủi vũ vủ rủ rũ phủ phũ nhủ nhũ mủ mũ hủ hũ chủ lũ cũ củ đủ đũ hổ hỗ lổ lỗ nổ nỗ rổ rỗ ngổ ngỗ bổ bỗ chổng trổng xổng hổng hỗng rỗng cổng cõng bỏng bõng lỏng lõng mỏng phỏng phõng
ngả ngã xả xã trả trã bả bã cả cã hả lả nhả nhã tả vả vã đãi đải hải hãi lải lãi mải mãi nải nãi phải rải rãi sải sãi thải vải vãi bảo bão cảo đảo đão hảo lảo lão mảo não ngảo ráo sảo tảo thảo xảo
bang hung ray tri hang san ong sung ham him han loan ke lo neo khan ran nhan bon dong roi toi kem kim tin tan tang lang sang thang mang vang trong rong long song cong hong phong bong gai bai mai lai hai tai cai khai thai
quen den len sen men ren then hen ken hoa loa toa xoa khoa mua lua thua tua cua bua rua chua đua xua khua cho lo to ho mo no do so vo bo co go nho tho xe che ve de me le te re tre khe nghe ghe be he ne
bao cao sao lao tao hao dao nao rao trao chao khao thao an ăn can dan gian lan man ngan nan quan than van xoan toan hoan khoan ngoan loan xuan tranh thanh canh danh hanh lanh manh nhanh xanh gay cay bay day hay may say tay thay vay xay
thon non con hon son ton von gio bia lia chia kia mia tia ria ngu tu cu su phu thu vu hu nhu lu ru cu bu mu du diu hiu riu thiu xiu ngam cam tam lam nam sam tham ham nham kham dam gam vai chai nhai vi ti di li si xi ki khi nghi phi thi bi mi ri tri chi nhi
bô nôi thê dơ cưa vê phông quây lươn cọ mọt gỉ nòi nguôi thây sê hê rơ tăn uý côn bân dông dôi vông thòi chùng cồn chưng hơ thơm đỉnh đĩnh bĩu mĩm tỉa kẽm gẫy gãy sửng sững hửng hững lửng lững vững bẫy bẩy nẫy nảy nãy
rẫy rẩy đẫy đẩy mẩy mẫy dẫy vẫy lẩy lẫy xẩy tẩy thẩy phẫu cẩu cẫu chẫu hẩu lẩu mẫu mẩu tẩu ẩu bửa bữa lửa sửa nửa nữa chửa chữa rửa rữa giữa vữa ngửa ngữa cửa tởm rởm lởm chởm sởn rỡn hẳn hẵng quẩn quẫn luẩn lẩn lẫn thẩn thẫn ngẩn ngẫn'''.split())


# Lỗi gõ còn sót lại sau hai cách lọc bên dưới.
DROP = set('''on my by rôi thă dă đă đâ iên nhữ dánh giư nãm đơi nãng chyện giì ngưi giớ dến tiển tịa nhiêm chứt đia nhiện giáy súa pênh rắng hiêu nghiếm thàng dơn phài lôn
thuy dum gii đân nhữn dất điêng việp nười giái dười xă pà vom tuyện nghệp gười khốt tryền uơ uyu cã triễn thướng giòng tiểng nhiền quới thồng thuân truyển pham cham den bui huyến ngưới ngưởng hoạc xuông bẳng luyên thạm hủa vường phuơng ưn uân uôn oay oao oem oen sem'''.split())


def junk(w):
    if w in DROP: return True
    if w in KEEP or w in RARE: return False
    if w in ENGLISH and plain(w) == w: return clean[w] < 3
    n = uni[w]
    s = U.normalize('NFC', ''.join(SWAP.get(c, c) for c in U.normalize('NFD', w)))
    if s != w and uni.get(s, 0) > 25 * n: return True
    return clean[w] < 2 and best[plain(w)] > (400 if plain(w) == w else 4000) * n


uni = {w: n for w, n in uni.items() if not junk(w)}


def spoken():
    """Số lần gặp từng từ, cặp, bộ ba trong từng nhóm câu nói thật. Mỗi video chỉ tính một cụm tối đa ba lần, và cụm phải có ở ít nhất ba video."""
    words = list(uni)
    ids = {w: i + 1 for i, w in enumerate(words)}
    memo = {}
    toks, vids, kinds, v = [], [], [], -1
    for l in open(SRC + '/noi.txt', encoding='utf8'):
        if l[0] == '@': v += 1; kinds.append(l[2:-1]); continue
        row = [0]
        for t in l.split():
            i = memo.get(t)
            if i is None: i = memo[t] = ids.get(norm(t), 0)
            row.append(i)
        toks.append(np.array(row, np.int64)); vids.append((v, len(row)))
    x = np.concatenate(toks); del toks
    vids = np.repeat(np.array([a for a, _ in vids]), np.array([b for _, b in vids]))
    # Video càng giống lời thoại hơn giống Wikipedia thì điểm càng cao.
    wiki = uni_wiki
    tw, tf = sum(wiki.values()) + 1e4, sum(freq.values()) + 1e6
    lean = np.array([0.] + [np.log((freq[w] + 100) / tf) - np.log((wiki[w] + 1) / tw) for w in words])
    ok = x > 0
    score = np.bincount(vids[ok], lean[x[ok]], v + 1) / np.maximum(1, np.bincount(vids[ok], minlength=v + 1))
    auto = np.array([k == 'máy' for k in kinds])
    mid = np.median(score[auto])
    group = np.array([('máy' if score[i] >= mid else 'xa') if a else kinds[i] for i, a in enumerate(auto)])
    n = len(words) + 1
    out = []
    for order in (1, 2, 3):
        key, good = x.copy(), ok.copy()
        for k in range(1, order):
            prev = np.concatenate([np.zeros(k, np.int64), x[:-k]])
            good &= prev > 0
            key += prev * n ** k
            good[k:] &= vids[k:] == vids[:-k]
        # Cụm đi qua chỗ ngắt có số 0 ở giữa nên đã bị loại.
        both, c = np.unique(key[good] * (v + 1) + vids[good], return_counts=True)
        key, vid = both // (v + 1), both % (v + 1)
        c = np.minimum(c, 3 if order > 1 else 30).astype(float)
        uniq, inv, many = np.unique(key, return_inverse=True, return_counts=True)
        ok3 = many >= 3
        parts = {}
        for g in SPOKEN:
            pick = (group == g)[vid]
            # Tatoeba tính mỗi câu là một video.
            parts[g] = np.bincount(inv[pick], c[pick], len(uniq))[ok3].astype(np.float32)
        out.append((uniq[ok3], parts))
    return words, out


def weigh(words, counted):
    n = len(words) + 1
    out = []
    for order, (uniq, parts) in enumerate(counted, 1):
        gain = sum(SPOKEN[g] * c ** (DAMP if order > 1 and g != 'tato' else 1) for g, c in parts.items())
        keep = gain >= (.25 if order < 3 else .4)
        if order == 1: out.append({words[k - 1]: s for k, s in zip(uniq[keep].tolist(), gain[keep].tolist())}); continue
        cols = []
        for _ in range(order): cols.append(uniq[keep] % n - 1); uniq = uniq // n
        out.append({tuple(words[i] for i in t): s for t, s in zip(zip(*(c.tolist() for c in cols[::-1])), gain[keep].tolist())})
    return out


if os.path.exists(SRC + '/noi.txt') and SHARE:
    one, two, three = weigh(*spoken())
    r = SHARE / (1 - SHARE) * sum(uni.values()) / sum(one.values())
    for w, n in one.items(): uni[w] += r * n
    bi.update(two); tri.update(three)
    print('câu nói thật', len(two), 'cặp', len(three), 'bộ ba')
print('âm tiết', len(uni), 'cặp', len(bi), 'bộ ba', len(tri))


def show(w):
    c = case[w]
    return w[0].upper() + w[1:] if c[True] > 6 * c[False] and c[True] >= 20 else w


def cased(p, w):
    if not p: return show(w)
    c = bcase[p, w]
    return w[0].upper() + w[1:] if c[True] > 3 * c[False] and c[True] >= 3 else w


fam = C.defaultdict(float)
for (a, b), n in bi.items():
    fam[plain(a), b, 0] = max(fam[plain(a), b, 0], n); fam[a, plain(b), 1] = max(fam[a, plain(b), 1], n)
rows, sums = C.defaultdict(dict), C.Counter()
everything = sum(uni.values())
for (a, b), n in bi.items():
    if a not in uni or b not in uni: continue
    sums[a] += n
    if n < 5 and max(fam[plain(a), b, 0], fam[a, plain(b), 1]) >= 100 * n: continue
    rows[a][b] = n
for (a, b, c), n in tri.items():
    sums[a, b] += n
    if n >= .8 and c in uni and a in uni and b in uni: rows[a, b][c] = n


# Bỏ mục mà mức dưới đã đoán gần đúng: phần mất đi là n * log(p đủ / p khi bỏ). K giống WordModel.
K1, K2 = 60 / SCALE, 20 / SCALE
def low(b, w):
    p = uni[w] / everything
    return ((rows[b].get(w, 0) if b in rows else 0) + K1 * p) / (sums[b] + K1)


def trim(k):
    if isinstance(k, tuple): return [(w, n) for w, n in rows[k].items() if n * math.log(1 + n / (K2 * low(k[1], w))) >= CUT3]
    return [(w, n) for w, n in rows[k].items() if n * math.log(1 + n / (K1 * uni[w] / everything)) >= CUT2]


os.makedirs(OUT, exist_ok=True)
kept = 0
with open(OUT + '/next-vi.txt', 'w', encoding='utf8') as f:
    def put(k, items, tot, prev):
        f.write(k + '\t' + str(max(1, round(SCALE * tot))) + '\t' + ' '.join(f'{cased(prev, w)}:{max(1, round(SCALE * n))}' for w, n in items) + '\n')
    top = sorted(uni.items(), key=lambda x: (-x[1], x[0]))
    put('', top, sum(uni.values()), '')
    for k in sorted(rows, key=lambda k: (k, '') if isinstance(k, str) else k):
        two = isinstance(k, tuple)
        items = sorted(trim(k), key=lambda x: (-x[1], x[0]))[:20 if two else 200]
        if not items or two and sums[k] < 1.6: continue
        kept += 1
        put(' '.join(k) if two else k, items, sums[k], k[1] if two else k)
with open(OUT + '/am-tiet.txt', 'w', encoding='utf8') as f: f.write('\n'.join([w for w, _ in top] + [w for w in LOAN if w not in uni]) + '\n')
hang = [w for w, n in seen.most_common() if n >= 30 and last[w] / n < .035 and w in uni]
with open(OUT + '/open-vi.txt', 'w', encoding='utf8') as f: f.write('\n'.join(hang) + '\n')
print('hàng', kept, 'chữ lửng', len(hang), hang[:60])
