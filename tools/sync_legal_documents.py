from pathlib import Path
from html import escape

root = Path(__file__).resolve().parents[1]
public = root / "public/legal"
assets = root / "app/src/main/assets/legal"
assets.mkdir(parents=True, exist_ok=True)
nav = '<nav aria-label="الوثائق"><a href="terms.html">الاتفاقية</a><a href="privacy.html">الخصوصية</a><a href="rights.html">حقوق الملكية</a><a href="delete-account.html">حذف الحساب</a></nav>'
style = "body{margin:0;font-family:system-ui,sans-serif;background:#f0f4f2;color:#163c43;line-height:1.9}main{max-width:760px;margin:auto;padding:28px 22px 64px}nav{display:flex;gap:14px;flex-wrap:wrap;padding-bottom:22px;border-bottom:1px solid #c8d5cf}a{color:#9a4326}h1{font-size:clamp(24px,5vw,36px);line-height:1.4}h2{font-size:20px;margin-top:32px;border-top:1px solid #c8d5cf;padding-top:22px}p{margin:12px 0;white-space:pre-line}footer{border-top:1px solid #c8d5cf;margin-top:32px;padding-top:16px}"

def html_doc(title, body):
    return ('<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8">'
            '<meta name="viewport" content="width=device-width,initial-scale=1">'
            f'<title>{escape(title)} — ترقّب</title><style>{style}</style></head>'
            f'<body><main>{nav}<h1>{escape(title)}</h1>{body}'
            '<footer><a href="https://www.tiktok.com/@rabieealiraqi">تواصل مع ربيع العراقي</a></footer></main></body></html>\n')

for slug in ("terms","privacy","rights"):
    markdown = (public / f"{slug}.md").read_text(encoding="utf-8-sig")
    title = markdown.splitlines()[0].removeprefix("# ")
    blocks=[]
    for block in markdown.split("\n\n")[1:]:
        block=block.strip()
        if not block: continue
        if block.startswith("## "):
            header, _, rest = block.partition("\n")
            blocks.append(f"<h2>{escape(header.removeprefix('## '))}</h2>")
            if rest: blocks.append(f"<p>{escape(rest)}</p>")
        else: blocks.append(f"<p>{escape(block)}</p>")
    (public / f"{slug}.html").write_text(html_doc(title,"".join(blocks)),encoding="utf-8")
    (assets / f"{slug}.md").write_text(markdown,encoding="utf-8")

delete_body = ("<p>لحذف حساب ترقّب وبياناته، افتح التطبيق ثم الإعدادات، الخصوصية، حذف حسابي وبياناتي. "
    "أكّد الطلب وأعد المصادقة عند مطالبتك بذلك.</p>"
    "<h2>طلب الحذف خارج التطبيق</h2>"
    "<p>تواصل مع <a href='https://www.tiktok.com/@rabieealiraqi'>ربيع العراقي على TikTok</a> "
    "واطلب حذف حساب ترقّب في رسالة خاصة. لا ترسل كلمة المرور أو رمز التحقق أو مفتاح الوسيط. "
    "قد نحتاج لإجراء تحقق مناسب من ملكية الحساب قبل الحذف. لا تضع بريدك أو معلوماتك الشخصية في التعليقات العامة.</p>"
    "<h2>ماذا يُحذف؟</h2><p>الحساب، ملفه، الإجابات، النتائج المخزنة، إثباتات الربط وبلاغات الدعم المرتبطة به، "
    "مع مراعاة ما يجب الاحتفاظ به قانونًا وما تديره الجهات الخارجية بصورة مستقلة. "
    "راجع <a href='privacy.html'>سياسة الخصوصية</a> لمزيد من التفاصيل.</p>")
(public / "delete-account.html").write_text(html_doc("حذف حساب ترقّب",delete_body),encoding="utf-8")
print("Synced 3 Markdown documents, 3 public policies, and 1 deletion page.")
