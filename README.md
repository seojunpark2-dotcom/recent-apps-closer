[최근 앱 닫기 v1.1.2 APK 바로 다운로드](https://github.com/seojunpark2-dotcom/recent-apps-closer/releases/download/v1.1.2/recent-apps-closer-v1.1.2.apk)

[한글 파일명으로 받기 (ZIP)](https://github.com/seojunpark2-dotcom/recent-apps-closer/releases/download/v1.1.2/recent-apps-closer-v1.1.2.zip) · [APK SHA-256 확인 파일](https://github.com/seojunpark2-dotcom/recent-apps-closer/releases/download/v1.1.2/recent-apps-closer-v1.1.2.apk.sha256)

# 최근 앱 닫기

Android 9 이상에서 매일 지정한 시간에 최근 앱 화면의 **모두 닫기** 버튼을 누릅니다. 화면이 꺼져 있으면 깨우고, 밀어서 여는 잠금화면에서는 Android에 잠금 해제를 요청합니다. 잠금이 그대로면 위로 밀기를 시도합니다. 실행 전 화면이 꺼져 있었다면 작업을 마치고 다시 끕니다.

## 설정

1. 위 링크에서 APK를 설치한 뒤 앱을 엽니다.
2. **권한** 탭의 접근성 설정에서 **최근 앱 닫기** 서비스를 켭니다. Android가 제한된 설정으로 차단하면 시스템 앱 정보에서 이 앱에 대한 제한된 설정을 허용한 뒤 다시 시도합니다.
3. **권한** 탭에서 정확한 알람과 실패 알림을 허용합니다.
4. **지금 실행**으로 휴대폰에서 모두 닫기가 작동하는지 확인합니다.
5. **예약** 탭에서 시간을 정하고 **매일 자동 실행**을 켭니다. 시간은 휴대폰의 현지 시간을 따릅니다.

PIN·패턴·비밀번호로 잠겨 있으면 실행을 중단하고 실패 알림을 보냅니다. 알림이 꺼져 있으면 앱 화면에서 마지막 실패 사유를 볼 수 있습니다. 최근 앱 화면의 버튼이 접근성 트리에 표시되는지는 기종과 런처에 따라 달라집니다. 휴대폰의 전원이 완전히 꺼져 있으면 실행할 수 없습니다.

## 빌드

Windows PowerShell에서 Android SDK Platform 35, Build Tools 35.0.1 및 JDK 17 이상을 준비하고 `./build.ps1`을 실행합니다. SDK나 JDK가 기본 위치와 다르면 `ANDROID_HOME`, `JAVA_HOME`을 지정합니다. APK는 `build/recent-apps-closer.apk`에 생성됩니다.
