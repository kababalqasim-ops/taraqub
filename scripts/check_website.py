from pathlib import Path
from html.parser import HTMLParser
from urllib.parse import urlsplit, unquote
import json, re
ROOT=Path(__file__).resolve().parents[1]/'website'
class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.ids=set(); self.links=[]; self.duplicates=[]; self.details=0
    def handle_starttag(self,tag,attrs):
        a=dict(attrs)
        if a.get('id'):
            if a['id'] in self.ids: self.duplicates.append(a['id'])
            self.ids.add(a['id'])
        if tag=='details': self.details+=1
        for key in ('href','src'):
            if a.get(key): self.links.append(a[key])
pages={}
for p in ROOT.rglob('*.html'):
    parser=Page(); parser.feed(p.read_text(encoding='utf-8')); pages[p]=parser
    assert not parser.duplicates, (p,parser.duplicates)
checks=0
for p,page in pages.items():
    for link in page.links:
        u=urlsplit(link)
        if u.scheme or u.netloc: continue
        path=unquote(u.path)
        target=(ROOT/path.lstrip('/') if path.startswith('/') else p.parent/path).resolve() if path else p
        assert target.is_relative_to(ROOT), (p,link)
        if target.is_dir(): target=target/'index.html'
        assert target.is_file(),(p,link)
        if u.fragment and target in pages: assert u.fragment in pages[target].ids,(p,link)
        checks+=1
css=(ROOT/'style.css').read_text(encoding='utf-8')
for item in re.findall(r'url\(["\']?([^)"\']+)["\']?\)',css):
    if not urlsplit(item).scheme:
        assert (ROOT/item).is_file(),item
        checks+=1
faq=Page(); faq.feed((ROOT/'index.html').read_text(encoding='utf-8-sig').split('id="faq-list"',1)[1].split('</section>',1)[0]); assert faq.details==10
for name in ('index.html','account.html','site.js','account.js'):
    assert not re.search(r'[\u064b-\u065f\u0670]', (ROOT/name).read_text(encoding='utf-8-sig')), name
assert set(json.loads((ROOT/'releases.json').read_text()))=={'github','uptodown','apkpure'}
assert json.loads((ROOT/'firebase-js-config.json').read_text())['projectId']=='gen-lang-client-0732975117'
print(f'PASS: {len(pages)} HTML pages; {checks} local links/assets; exactly 10 FAQs; catalog and Firebase project.')
