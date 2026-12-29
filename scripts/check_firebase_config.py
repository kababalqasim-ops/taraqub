"""Validate local Firebase routing without logging API keys, OAuth IDs or credentials."""
import json
import re
from pathlib import Path
from xml.etree import ElementTree

root = Path(__file__).resolve().parents[1]
def load(path):
    return json.loads((root / path).read_text(encoding="utf-8"))

config = load("app/google-services.json")
project = load(".firebaserc")["projects"]["default"]
assert project == config["project_info"]["project_id"], "Firebase project mismatch"
gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
package = re.search(r'applicationId\s*=\s*"([^"]+)"', gradle).group(1)
clients = [c for c in config["client"] if c["client_info"].get("android_client_info", {}).get("package_name") == package]
assert clients, "Android application ID is not registered in the local Firebase configuration"
assert any(o.get("client_type") == 3 for c in clients for o in c.get("oauth_client", [])), "Missing Google web OAuth client in local Firebase configuration"
db = ElementTree.parse(root / "app/src/main/res/values/firebase_applet_config.xml").find("./string[@name='firestore_database_id']").text
assert any(row.get("database") == db and row.get("rules") == "firestore.rules" for row in load("firebase.json")["firestore"]), "Firestore database/rules mismatch"
env = root / "functions" / f".env.{project}"
if env.exists():
    values = dict(line.split("=", 1) for line in env.read_text(encoding="utf-8").splitlines() if line and not line.startswith("#") and "=" in line)
    assert values.get("TARAQUB_DATABASE_ID") == db, "Cloud Functions database mismatch"
    assert values.get("TARAQUB_TIKTOK_CALLBACK") == f"https://us-central1-{project}.cloudfunctions.net/tiktokCallback", "OAuth callback project mismatch"
print(f"PASS: project {project}; registered application {package}; named database matches rules. Local configuration only.")
