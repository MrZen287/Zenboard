#!/usr/bin/env python3
"""Lọc câu nói thật cho tao-bang.py.

Cách chạy: loc-phu-de.py <thư mục YODAS2> <vie_sentences.tsv> <tệp ra> [thư mục bài đo]
  YODAS2     tệp data/vi000|vi100|vi101/text/*.json của huggingface.co/datasets/espnet/yodas2,
             đổi tên thành vi000-00000000.json... Phụ đề YouTube do chủ video đăng theo CC BY 3.0.
  Tatoeba    downloads.tatoeba.org, câu tiếng Việt, CC BY 2.0.
  bài đo     văn bản dùng để đo; video hay câu nào trùng 8 chữ liền nhau với nó thì bỏ cả, để điểm đo không bị thổi lên.

Tệp ra chỉ còn chữ thường: số, thư điện tử, đường dẫn và chữ không phải tiếng Việt đều thành chỗ ngắt.
Mỗi video mở đầu bằng dòng "@ nguồn" (tay: phụ đề người viết, máy: phụ đề tự động, tato: Tatoeba).
"""
import collections as C, glob, html, json, multiprocessing as M, os, re, sys, unicodedata as U

WORD = re.compile(r"[^\W\d_]+|[^\w\s]|\S")
URL = re.compile(r'\S*(?:@|://|www\.|\.com|\.vn|\.net)\S*|\S*\d\S*')
NOISE = re.compile(r'\[[^\]]*\]|\([^)]*\)|♪|<[^>]+>')
# Lời xin đăng ký kênh có ở hầu hết video, để lại thì "đăng ký" lúc nào cũng gợi ý "kênh".
PLUG = re.compile(r'\b(?:(?:nhấn|bấm|ấn|hãy|nhớ|và|để|like|share|nút|cho|mình|ủng hộ|theo dõi) )*(?:đăng (?:ký|kí)(?: (?:và|cho|theo dõi|ủng hộ|mình|em|anh|chị|bọn|chúng|tôi|nhé|để))* kênh|ủng hộ kênh|(?:bấm|nhấn|ấn|bật)(?: \w+){0,3} chuông|like (?:và )?(?:share|đăng (?:ký|kí)))(?: (?:của|mình|để|ủng hộ|em|anh|chị|chúng|tôi|nhé|nha|này|youtube))*', re.I)
HEADS = 'ngh ng nh ch gh gi kh ph qu th tr b c d đ g h k l m n p r s t v x'.split()
SHAPE = re.compile(r'(?:' + '|'.join(HEADS) + r')?[aăâeêioôơuưy]{1,3}(?:ch|ng|nh|c|m|n|p|t)?$')


def shaped(w):
    b = ''.join(c for c in U.normalize('NFD', w) if c not in '\u0301\u0300\u0309\u0303\u0323')
    return bool(SHAPE.match(U.normalize('NFC', b)))


cache = {}


def clean(text):
    """Các đoạn chữ liền nhau trong một câu."""
    text = PLUG.sub(' . ', NOISE.sub(' . ', html.unescape(html.unescape(U.normalize('NFC', text)))))
    out, bad, n = [[]], 0, 0
    for t in WORD.findall(URL.sub(' . ', text)):
        w = cache.get(t)
        if w is None: w = cache[t] = t.lower() if t[0].isalpha() and shaped(t.lower()) else ('' if t[0].isalpha() else '.')
        if t[0].isalpha(): n += 1
        if w == '': bad += 1
        if w in ('', '.'):
            if out[-1]: out.append([])
        # "ừ ừ", "à à" là tiếng ồn mà máy nghe ra.
        elif len(out[-1]) >= 1 and out[-1][-1] == w and w in ('ừ', 'à', 'ờ', 'ạ', 'á', 'ơ', 'ồ'): pass
        else: out[-1].append(w)
    return [s for s in out if len(s) > 1], bad, n


def grams(s, k=8): return (hash(tuple(s[i:i + k])) for i in range(len(s) - k + 1))


def video(kind, d):
    parts, end, prev = [], None, ''
    for k, t in d['text'].items():
        a, b = (int(x) for x in k.rsplit('-', 2)[1:])
        t = t.strip()
        # Một câu nói thường bị cắt thành nhiều dòng phụ đề.
        if kind == 'máy': glue = end is not None and a - end <= 30
        else: glue = prev and not re.search(r'[.?!…:;"”)\]]$', prev) and t[:1].islower() and a - end <= 100
        parts.append((' ' if glue else ' . ') + t)
        end, prev = b, t
    return ''.join(parts)


def work(f):
    kind = 'tay' if '/vi000' in f else 'máy'
    out, why = [], C.Counter()
    for d in json.load(open(f, encoding='utf8')):
        seg, bad, n = clean(video(kind, d))
        size = sum(map(len, seg))
        if size < 8: why['ngắn'] += 1; continue
        if bad > .2 * n: why['không phải tiếng Việt'] += 1; continue
        marks = sum(not w.isascii() for s in seg for w in s)
        if marks < .45 * size: why['không dấu'] += 1; continue
        if len({w for s in seg for w in s}) < .05 * min(size, 1000): why['lặp'] += 1; continue
        if any(g in TEST for s in seg for g in grams(s)): why['trùng bài đo'] += 1; continue
        out.append((kind, seg))
    return out, why


def main():
    global TEST
    src, tato, dst = sys.argv[1:4]
    TEST = set()
    for f in glob.glob(sys.argv[4] + '/*') if len(sys.argv) > 4 else []:
        # Nối cả tệp rồi bỏ dấu câu, vì cách cắt dòng của hai bên khác nhau.
        s = [w for w in re.findall(r'[^\W\d_]+', open(f, encoding='utf8').read().lower())]
        TEST.update(grams(s))
        for seg in clean(open(f, encoding='utf8').read())[0]: TEST.update(grams(seg))
    why, lines, n = C.Counter(), C.Counter(), C.Counter()
    with M.get_context('fork').Pool() as p, open(dst, 'w', encoding='utf8') as o:
        for out, w in p.imap(work, sorted(glob.glob(src + '/*.json')), 4):
            why.update(w)
            for kind, seg in out:
                keep = []
                for s in seg:
                    # Lời chào kênh, quảng cáo, video đăng lại: mỗi câu dài chỉ giữ ba lần.
                    if 4 <= len(s) <= 60:
                        h = hash(tuple(s)); lines[h] += 1
                        if lines[h] > 3: why['câu lặp'] += 1; continue
                    elif len(s) > 60:
                        h = hash(tuple(s[20:50])); lines[h] += 1
                        if lines[h] > 1: why['đoạn đăng lại'] += 1; continue
                    keep.append(s)
                if not keep: continue
                o.write('@ ' + kind + '\n' + '\n'.join(' '.join(s) for s in keep) + '\n')
                n[kind] += sum(map(len, keep)); n['video ' + kind] += 1
        for l in open(tato, encoding='utf8'):
            seg = clean(l.split('\t')[2])[0]
            if any(g in TEST for s in seg for g in grams(s)): why['tato trùng'] += 1; continue
            if seg: o.write('@ tato\n' + '\n'.join(' '.join(s) for s in seg) + '\n'); n['tato'] += sum(map(len, seg))
    print('bỏ', dict(why)); print('giữ', dict(n))


if __name__ == '__main__': main()
