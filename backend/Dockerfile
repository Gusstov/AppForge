FROM eclipse-temurin:17-jdk-jammy

ENV ANDROID_HOME=/opt/android-sdk \
    DEBIAN_FRONTEND=noninteractive
ENV PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools

# ── System packages ────────────────────────────────────────────────────────
RUN apt-get update && apt-get install -y --no-install-recommends \
        wget unzip python3 python3-pip \
    && rm -rf /var/lib/apt/lists/*

# ── Android SDK command-line tools ─────────────────────────────────────────
RUN mkdir -p $ANDROID_HOME/cmdline-tools && \
    wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip \
         -O /tmp/cmdtools.zip && \
    unzip -q /tmp/cmdtools.zip -d $ANDROID_HOME/cmdline-tools && \
    mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest && \
    rm /tmp/cmdtools.zip

# Accept licenses and install required SDK components
RUN yes | sdkmanager --licenses > /dev/null && \
    sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"

WORKDIR /app

# ── Python dependencies ────────────────────────────────────────────────────
COPY requirements.txt .
RUN pip3 install --no-cache-dir -r requirements.txt

# ── Copy backend source ────────────────────────────────────────────────────
COPY . .

# ── Generate Gradle 8.5 wrapper in template ────────────────────────────────
# (Download Gradle 8.5 temporarily just to run the wrapper task)
RUN wget -q https://services.gradle.org/distributions/gradle-8.5-bin.zip \
         -O /tmp/gradle.zip && \
    unzip -q /tmp/gradle.zip -d /tmp/ && \
    /tmp/gradle-8.5/bin/gradle wrapper --gradle-version 8.5 \
        --project-dir /app/template && \
    chmod +x /app/template/gradlew && \
    rm -rf /tmp/gradle-8.5 /tmp/gradle.zip

# Write local.properties so the pre-warm build can find the SDK
RUN echo "sdk.dir=$ANDROID_HOME" > /app/template/local.properties

# ── Pre-warm: download all Gradle + Compose dependencies at image-build time
# This makes runtime builds fast (no dependency downloads needed).
RUN mkdir -p /app/template/app/src/main/java/com/generated/app && \
    cat > /app/template/app/src/main/java/com/generated/app/MainActivity.kt << 'EOF'
package com.generated.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Text("Ready") } }
    }
}
EOF

RUN cd /app/template && \
    ./gradlew assembleDebug --no-daemon 2>&1 | tail -10

# Remove placeholder — server writes real code at runtime
RUN rm /app/template/app/src/main/java/com/generated/app/MainActivity.kt

# ── Runtime ────────────────────────────────────────────────────────────────
EXPOSE 5001
CMD ["python3", "server.py"]
