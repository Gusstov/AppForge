#!/usr/bin/env python3
"""
AppForge Build Server
Receives generated Kotlin source code, builds it into an APK, and returns the binary.
"""

import logging
import os
import shutil
import subprocess
import tempfile
import uuid

from flask import Flask, jsonify, request, send_file

app = Flask(__name__)
logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
log = logging.getLogger(__name__)

TEMPLATE_DIR = os.path.join(os.path.dirname(__file__), "template")
ANDROID_HOME = os.environ.get(
    "ANDROID_HOME",
    os.path.expanduser("~/Library/Android/sdk"),  # macOS default
)


@app.route("/health")
def health():
    return jsonify({"status": "ok", "android_home": ANDROID_HOME})


@app.route("/build", methods=["POST"])
def build_apk():
    data = request.get_json(force=True, silent=True)
    if not data or "source_code" not in data:
        return jsonify({"error": "Request body must be JSON with a 'source_code' field"}), 400

    source_code: str = data["source_code"]
    app_name: str = data.get("app_name", "Generated App")

    build_id = uuid.uuid4().hex[:8]
    build_dir = os.path.join(tempfile.gettempdir(), f"appforge_{build_id}")

    try:
        # ── 1. Copy template ──────────────────────────────────────────────────
        if not os.path.isdir(TEMPLATE_DIR):
            return jsonify({"error": "Template directory not found. Run setup.sh first."}), 500

        shutil.copytree(TEMPLATE_DIR, build_dir)
        log.info("Build %s: copied template to %s", build_id, build_dir)

        # ── 2. Write generated source ─────────────────────────────────────────
        main_kt = os.path.join(
            build_dir, "app", "src", "main",
            "java", "com", "generated", "app", "MainActivity.kt",
        )
        os.makedirs(os.path.dirname(main_kt), exist_ok=True)
        with open(main_kt, "w", encoding="utf-8") as f:
            f.write(source_code)

        # ── 3. Write app name into strings.xml ───────────────────────────────
        strings_xml = os.path.join(
            build_dir, "app", "src", "main", "res", "values", "strings.xml"
        )
        with open(strings_xml, "w", encoding="utf-8") as f:
            safe_name = app_name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            f.write(f'<?xml version="1.0" encoding="utf-8"?>\n')
            f.write(f"<resources>\n    <string name=\"app_name\">{safe_name}</string>\n</resources>\n")

        # ── 4. Write local.properties ─────────────────────────────────────────
        with open(os.path.join(build_dir, "local.properties"), "w") as f:
            sdk_path = ANDROID_HOME.replace("\\", "/")
            f.write(f"sdk.dir={sdk_path}\n")

        # ── 5. Run Gradle ─────────────────────────────────────────────────────
        gradlew = os.path.join(build_dir, "gradlew")
        if not os.path.isfile(gradlew):
            return jsonify({"error": "gradlew not found in template. Run setup.sh first."}), 500

        os.chmod(gradlew, 0o755)

        env = {**os.environ, "ANDROID_HOME": ANDROID_HOME, "TERM": "dumb"}
        result = subprocess.run(
            [gradlew, "assembleDebug", "--no-daemon", "--stacktrace"],
            cwd=build_dir,
            env=env,
            capture_output=True,
            text=True,
            timeout=360,
        )

        if result.returncode != 0:
            log.error("Build %s FAILED\nSTDOUT:\n%s\nSTDERR:\n%s",
                      build_id, result.stdout[-4000:], result.stderr[-2000:])
            return jsonify({
                "error": "Gradle build failed",
                "stdout": result.stdout[-4000:],
                "stderr": result.stderr[-2000:],
            }), 500

        log.info("Build %s: Gradle succeeded", build_id)

        # ── 6. Locate APK ──────────────────────────────────────────────────────
        apk_dir = os.path.join(build_dir, "app", "build", "outputs", "apk", "debug")
        apk_files = [f for f in os.listdir(apk_dir) if f.endswith(".apk")]
        if not apk_files:
            return jsonify({"error": "Build succeeded but no APK was produced"}), 500

        apk_path = os.path.join(apk_dir, apk_files[0])
        log.info("Build %s: returning APK %s (%d bytes)", build_id, apk_files[0], os.path.getsize(apk_path))

        return send_file(
            apk_path,
            mimetype="application/vnd.android.package-archive",
            as_attachment=True,
            download_name="generated_app.apk",
        )

    except subprocess.TimeoutExpired:
        log.error("Build %s timed out", build_id)
        return jsonify({"error": "Build timed out (6-minute limit exceeded)"}), 504

    except Exception as exc:
        log.exception("Build %s: unexpected error", build_id)
        return jsonify({"error": str(exc)}), 500

    finally:
        shutil.rmtree(build_dir, ignore_errors=True)


if __name__ == "__main__":
    port = int(os.environ.get("PORT", 5001))
    debug = os.environ.get("DEBUG", "false").lower() == "true"
    app.run(host="0.0.0.0", port=port, debug=debug)
