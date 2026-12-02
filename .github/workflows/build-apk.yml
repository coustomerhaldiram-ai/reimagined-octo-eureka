name: Build Shivani Android APK

on:
push:
branches: [ main, master ]
workflow_dispatch:

jobs:
build-apk:
runs-on: ubuntu-latest

steps:
  - name: Checkout Repository
    uses: actions/checkout@v4

  - name: Set up JDK 17
    uses: actions/setup-java@v4
    with:
      java-version: '17'
      distribution: 'temurin'

  - name: Set up Android SDK
    uses: android-actions/setup-android@v3

  - name: Generate Complete Android Project Structure
    run: |
      mkdir -p app/src/main/java/com/shivani/companion

      # Copy MainActivity.kt from root (or ShivaniBackgroundApp.kt) into package folder
      if [ -f "MainActivity.kt" ]; then
        cp MainActivity.kt app/src/main/java/com/shivani/companion/MainActivity.kt
      elif [ -f "ShivaniBackgroundApp.kt" ]; then
        cp ShivaniBackgroundApp.kt app/src/main/java/com/shivani/companion/MainActivity.kt
      else
        echo "Error: MainActivity.kt ya ShivaniBackgroundApp.kt file nahi mili!"
        exit 1
      fi

      # 1. Create gradle.properties
      cat << 'EOF' > gradle.properties
      org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
      android.useAndroidX=true
      kotlin.code.style=official
      EOF

      # 2. Create settings.gradle
      cat << 'EOF' > settings.gradle
      pluginManagement {
          repositories {
              google()
              mavenCentral()
              gradlePluginPortal()
          }
      }
      dependencyResolutionManagement {
          repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
          repositories {
              google()
              mavenCentral()
          }
      }
      rootProject.name = "Shivani"
      include ':app'
      EOF

      # 3. Create root build.gradle
      cat << 'EOF' > build.gradle
      plugins {
          id 'com.android.application' version '8.5.2' apply false
          id 'org.jetbrains.kotlin.android' version '1.9.24' apply false
      }
      EOF

      # 4. Create app/build.gradle
      cat << 'EOF' > app/build.gradle
      plugins {
          id 'com.android.application'
          id 'org.jetbrains.kotlin.android'
      }

      android {
          namespace 'com.shivani.companion'
          compileSdk 34

          defaultConfig {
              applicationId "com.shivani.companion"
              minSdk 26
              targetSdk 34
              versionCode 1
              versionName "1.0"
          }

          buildTypes {
              release {
                  minifyEnabled false
              }
          }

          compileOptions {
              sourceCompatibility JavaVersion.VERSION_17
              targetCompatibility JavaVersion.VERSION_17
          }

          kotlinOptions {
              jvmTarget = '17'
          }
      }

      dependencies {
          implementation 'androidx.core:core-ktx:1.13.1'
          implementation 'androidx.appcompat:appcompat:1.7.0'
      }
      EOF

      # 5. Create AndroidManifest.xml with 24/7 Mic Service & AppCompat Theme
      cat << 'EOF' > app/src/main/AndroidManifest.xml
      <?xml version="1.0" encoding="utf-8"?>
      <manifest xmlns:android="http://schemas.android.com/apk/res/android">

          <uses-permission android:name="android.permission.INTERNET" />
          <uses-permission android:name="android.permission.RECORD_AUDIO" />
          <uses-permission android:name="android.permission.WAKE_LOCK" />
          <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
          <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
          <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
          <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />

          <application
              android:allowBackup="true"
              android:label="Shivani"
              android:supportsRtl="true"
              android:theme="@style/Theme.AppCompat.DayNight.NoActionBar">

              <activity
                  android:name=".MainActivity"
                  android:exported="true">
                  <intent-filter>
                      <action android:name="android.intent.action.MAIN" />
                      <category android:name="android.intent.category.LAUNCHER" />
                  </intent-filter>
              </activity>

              <service
                  android:name=".ShivaniForegroundService"
                  android:enabled="true"
                  android:exported="false"
                  android:foregroundServiceType="microphone" />
          </application>

      </manifest>
      EOF

  - name: Build Debug APK
    run: gradle assembleDebug

  - name: Upload Shivani APK
    uses: actions/upload-artifact@v4
    with:
      name: Shivani-Android-APK
      path: app/build/outputs/apk/debug/app-debug.apk
