"""Conservative tracked and non-ignored untracked file scan; never prints matched values."""
import re
import subprocess
from pathlib import Path

patterns = {
    "private key": re.compile(rb"-----BEGIN (?:RSA |EC |OPENSSH |ENCRYPTED )?PRIVATE KEY-----"),
    "service account key": re.compile(rb'"private_key"\s*:\s*"[^"\s]{20,}'),
    "GitHub credential": re.compile(rb"(?:gh[opusr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{50,})"),
    "AWS access key": re.compile(rb"\b(?:AKIA|ASIA)[A-Z0-9]{16}\b"),
}
files = subprocess.check_output(["git", "ls-files", "--cached", "--others", "--exclude-standard", "-z"]).decode("utf-8").split("\0")
found = []
for name in sorted(set(filter(None, files))):
    if name == "scripts/check_secrets.py":
        continue
    p = Path(name)
    if p.is_symlink() or not p.is_file():
        continue
    if p.suffix.lower() in {".jks", ".keystore", ".p12", ".key"}:
        found.append(("signing or key file", name))
    if p.stat().st_size > 5_000_000:
        continue
    content = p.read_bytes()
    if b"\0" in content[:4096]:
        continue
    for category, regex in patterns.items():
        if regex.search(content):
            found.append((category, name))
for category, path in found:
    print(f"Potential credential ({category}): {path}")
print(f"Tracked and non-ignored untracked scan: {len(found)} potential findings; does not prove absence of secrets.")
raise SystemExit(bool(found))
