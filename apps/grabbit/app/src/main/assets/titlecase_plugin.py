# Grabbit: names in Title Case (first letter of every word capital, the rest small).
# Words that are always written in capitals stay that way; in a title typed in mixed case, words the uploader wrote
# fully in capitals (AR, KK) are kept too. Never fails a download: any problem leaves the names as they were.
import re

from yt_dlp.postprocessor.common import PostProcessor

KEEP = {w.upper(): w for w in (
    'DJ', 'MC', 'MTV', 'AR', 'BTS', 'EXO', 'USA', 'UK', 'UAE', 'EDM', 'LoFi', 'HD', 'HDR', 'UHD', 'FHD', '4K', '8K',
    '3D', 'VR', 'TV', 'OST', 'BGM', 'EP', 'LP', 'NCS', 'KK', 'MJ', 'RD', 'SPB', 'ABBA', 'AC/DC', 'NYC', 'BBC', 'HBO',
    'WWE', 'IPL', 'ICC', 'ISRO', 'UPSC', 'BPSC', 'STET', 'TRE', 'CTET', 'NEET', 'JEE', 'SSC', 'MCQ', 'PDF', 'VEVO',
    'II', 'III', 'IV', 'VI', 'VII', 'VIII', 'IX', 'XI', 'XII', 'XIII', 'XIV', 'XV', 'XX',
)}
TOKEN = re.compile(r"[^\s\-/()\[\]{}|,.:;!?\"“”«»_+&*#@~]+|.", re.S)


def title_case(text):
    if not isinstance(text, str) or not text.strip():
        return text
    letters = [c for c in text if c.isalpha() and c.lower() != c.upper()]
    if not letters:
        return text  # no cased letters (Hindi script, numbers): nothing to do
    mixed = any(c.isupper() for c in letters) and any(c.islower() for c in letters)
    out = []
    for tok in TOKEN.findall(text):
        cased = [c for c in tok if c.lower() != c.upper()]
        if not cased:
            out.append(tok)
            continue
        canon = KEEP.get(tok.upper())
        if canon:
            out.append(canon)
            continue
        if mixed and len(cased) >= 2 and all(c.isupper() for c in cased):
            out.append(tok)  # written fully in capitals on purpose
            continue
        done, first = [], True
        for c in tok:
            if c.lower() != c.upper():
                done.append(c.upper() if first else c.lower())
                first = False
            else:
                done.append(c)
        out.append(''.join(done))
    return ''.join(out)


FIELDS = ('title', 'track', 'alt_title', 'artist', 'artists', 'creator', 'creators', 'album', 'album_artist',
          'album_artists', 'uploader', 'channel', 'composer', 'composers')


class GrabbitTitleCasePP(PostProcessor):
    def __init__(self, downloader=None, skip=''):
        super().__init__(downloader)
        self._skip = {s for s in str(skip).split(',') if s}

    def run(self, info):
        try:
            for f in FIELDS:
                if f in self._skip or f not in info:
                    continue
                v = info[f]
                if isinstance(v, str):
                    info[f] = title_case(v)
                elif isinstance(v, list):
                    info[f] = [title_case(x) if isinstance(x, str) else x for x in v]
        except Exception as e:  # never cost the download
            self.report_warning(f'Title Case skipped: {e}')
        return [], info
