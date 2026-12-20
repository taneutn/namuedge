# namuedge (ZUI / Android용 독립 엣지 패널 APK)

One UI 9 스타일의 **독립 엣지 패널 앱**입니다. 루팅이나 프레임워크 패치 없이 ZUI를 포함한 일반 Android 기기에서 동작합니다.

- 앱 이름: **namuedge**
- 패키지: `com.taneutn.edgepanel` (기존 v1.0.0 설치본과의 덮어쓰기 업데이트 호환을 위해 유지)
- 최소 Android: 10 (API 29)
- 대상 Android: 16 (API 36) / Android 17(ZUI) 동작
- 언어: Java (Android SDK 표준 위젯만 사용, 외부 라이브러리 없음)

![설정 화면](docs/screenshots/settings.png)
![핸들 스타일](docs/screenshots/handle-style.png)
![앱 패널](docs/screenshots/panel-apps.png)

## 주요 기능

- **엣지 핸들**: 화면 왼쪽/오른쪽 가장자리에 **단색(원 컬러) 솔리드 핸들**로 표시(줄무늬·멀티컬러 패턴 없음). 평소에는 화면 가장자리에 **더 깊이 박혀** 일부만 보이고, 손을 대면 왼쪽(왼쪽 핸들은 오른쪽)으로 **미끄러져 나오는 애니메이션**이 실행됩니다. 세로 드래그로 위치 이동. **탭이 아니라 핸들을 안쪽으로 슬라이드(오른쪽→왼쪽)했을 때만** 패널이 열리며, 제스처 중 핸들이 살짝 커졌다가 스프링(오버슈트) 애니메이션으로 튕기며 돌아옵니다. **핸들을 길게 누르면 서클앤서치/기본 어시스턴트(또는 제조사 AI·스마트 셀렉트)를 실행**하며 설정에서 끄고 켤 수 있습니다.
  - 색상(프리셋 + HSV 직접 지정), 투명도(0~90%), 세로 길이(32~384dp, 기존 대비 최대 4배), 가로 두께(2~64dp, 기존 대비 최대 4배), 모서리 둥글기(0~32dp), 테두리 색상·두께(0~6dp)
- **엣지 패널**: 화면 가장자리에서 슬라이드되어 나오는 둥근 패널. 기존 대비 **면적 약 30% 축소** 후 한 번 더 **슬림한 폭**으로 다듬었고, v1.0.6에서 **가로 폭을 30% 더 축소**했습니다. Namu Panel의 패널 바탕색(`#383C3F`)을 참조해 흰색 10%를 섞은 글래스 색(`#4C5053`) + 반투명(α 85%) + 블러(Android 12+ 블러 비하인드 요청, 미지원 기기에서는 반투명 글래스로 대체) + 얇은 흰 테두리. 손가락을 따라 미끄러져 나오고 One UI 스타일 감속 애니메이션으로 열고 닫힙니다.
  - 하단 **전체 앱(그리드 아이콘)·편집(연필 아이콘)** 은 스크린샷처럼 투명 배경의 흰색 아이콘 버튼으로 패널 하단 중앙에 배치
  - 패널 왼쪽 아래 **바깥쪽**의 원형 ⚙ 버튼은 namuedge 앱 설정 화면을 여는 버튼
  - 패딩과 여백을 줄여 아이콘 밀도를 높였고, v1.0.6에서 **아이콘 기본 크기를 10% 키워 46dp**로 조정했습니다. **설정 → 아이콘 크기**에서 앱·도구 아이콘 크기를 28~72dp로 조절할 수 있습니다.
  - **앱 그리드는 한 화면에 세로 7줄**이 정확히 보이도록 고정되며, 7줄을 넘으면 스크롤됩니다. 스크롤바는 표시하지 않고 부드러운 스크롤 애니메이션을 사용합니다.
  - **1열 모드**에서는 앱·도구 이름 텍스트를 표시하지 않고 아이콘만 보여 줍니다.
  - 앱을 **길게 누른 뒤 드래그**해 즐겨찾기 순서를 바꿀 수 있으며, 위/아래 가장자리로 끌면 자동 스크롤됩니다.
  - **설정 → 패널 페이지 관리**에서 앱·Music·도구 페이지를 삭제하거나 다시 추가할 수 있습니다.
- **색감**: One UI / namuhome 블루 강조색(`#4C9BFF`) + Namu Panel / namuhome 계열 틸 다크 표면(`#101415`·`#1F2628`), 서브텍스트 `#A9B5B6`, 성공 `#8FD6A5`, 경고 `#FF8A66`.
- **패널 종류**
  - **앱**: 설치된 앱 그리드. 기본 2열(One UI 스타일, 첫 2개 앱 아래 점선 구분), 설정에서 1열/2열 선택 가능. 즐겨찾기 편집, 전체 앱 보기, 길게 눌러 순서 변경, 한 화면에 7줄 표시 후 스크롤.
  - **Music**: 재생 중인 음악의 앨범 아트·제목·아티스트·재생 컨트롤·진행바 표시 (알림 접근 권한 필요, MediaSession 사용).
  - **도구**: 설정·Wi‑Fi·블루투스·소리·디스플레이·배터리·앱·홈 바로가기.
- **설정 화면** (One UI 9 스타일)
  - 사용 중 스위치
  - 패널 선택 (앱 / Music / 도구)
  - 핸들 위치(왼쪽/오른쪽), 세로 위치, 세로 길이(최대 384dp), 가로 두께(최대 64dp), 모서리 둥글기(0~32dp), 색상(프리셋 + HSV 직접 지정), 투명도, 테두리 색상·두께
  - 핸들 영역 제스처 우선권(시스템 뒤로가기·사이드 제스처 제외 요청)으로 시스템 제스처와 겹침 방지
  - 표시할 화면, 가로 모드에서 사용
  - 길게 눌러 서클앤서치/기본 어시스턴트 실행 (기기에 AI Select/스마트 셀렉트 앱이 있으면 우선 실행, 끄고 켤 수 있음)
  - 권한 상태 표시 및 바로가기
- **백그라운드 유지**: 포그라운드 서비스 + 부팅 시 자동 시작(권한 허용 시)
- **업데이트 확인**: GitHub Releases 최신 버전을 확인하고 새 버전 APK를 내려받아 기존 앱 위에 설치

## 설치

1. [Releases](../../releases/latest)에서 최신 `namuedge-vX.Y.Z.apk`를 내려받습니다.
2. APK를 설치합니다. (출처를 알 수 없는 앱 설치 허용 필요)
3. 앱을 열고 **다른 앱 위에 표시** 권한을 허용합니다. → 엣지 핸들이 화면 가장자리에 나타납니다.
4. 선택 권한
   - **알림 권한**: 포그라운드 서비스 알림 표시
   - **알림 접근 (Music 패널)**: 재생 중인 음악 정보 표시
5. 제조사 절전 정책으로 서비스가 종료되지 않도록 배터리 최적화 예외를 허용하는 것을 권장합니다.

## 업데이트

- 앱 설정 화면 맨 아래 **업데이트 확인**을 누르면 GitHub Releases의 최신 버전과 현재 버전을 비교합니다.
- 새 버전이 있으면 **업데이트** 버튼으로 APK를 내려받아 기존 앱 위에 설치합니다.
- 모든 릴리스는 동일한 릴리스 키로 서명되므로 삭제하지 않고 업데이트할 수 있습니다.
- 새 버전 배포(관리자): `app/build.gradle`의 `versionCode`/`versionName`을 올리고 커밋 후 태그를 푸시하면 GitHub Actions가 서명된 APK를 빌드해 Release에 자동 업로드합니다.

```bash
# 예: v1.0.1 배포
# app/build.gradle: versionCode 2, versionName '1.0.1'
git commit -am "release v1.0.1"
git tag v1.0.1
git push origin main --tags
```

## 빌드

필요 환경: JDK 17 이상, Android SDK Platform 36 / Build-Tools 36.0.0

```bash
./gradlew assembleDebug
# 릴리스 서명 빌드: 루트에 keystore.properties 필요 (keystore.properties.example 참고)
./gradlew assembleRelease
```

- 결과물: `app/build/outputs/apk/debug/app-debug.apk`, `app/build/outputs/apk/release/app-release.apk`
- 릴리스 서명 정보(`keystore.properties`, `keystore/`)는 저장소에 커밋하지 않습니다. GitHub Actions에서는 Secrets(`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`)로 주입합니다.

## 권한 설명

| 권한 | 용도 |
|---|---|
| `SYSTEM_ALERT_WINDOW` | 화면 가장자리 핸들·패널 오버레이 표시 |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | 오버레이 유지용 포그라운드 서비스 |
| `POST_NOTIFICATIONS` | 포그라운드 서비스 알림 |
| `RECEIVE_BOOT_COMPLETED` | 재부팅 후 자동 시작(선택) |
| `INTERNET` | GitHub Releases 업데이트 확인 |
| 알림 접근(NotificationListenerService) | Music 패널의 MediaSession 정보 읽기 |
| `VIBRATE` | 핸들 길게 누르기 피드백 |

앱은 광고·분석 도구를 포함하지 않으며, 설치된 앱 목록은 기기 안에서만 앱 패널 표시용으로 사용합니다.

## 구조

```
app/src/main/java/com/taneutn/edgepanel/
  MainActivity.java          설정 화면
  EdgePanelService.java      오버레이 핸들·패널 서비스
  PanelView.java             패널 UI (앱/Music/도구)
  HandleView.java            엣지 핸들 뷰
  HandlePreviewView.java     설정 미리보기
  MusicSessionHelper.java    MediaSession 연동
  EdgeNotificationListener.java
  AppRepository.java         설치 앱 목록/실행
  UpdateChecker.java         GitHub Releases 업데이트 확인
  Prefs.java / Ui.java / TransportButton.java / BootReceiver.java
```

## 참고

- 본 앱은 삼성 One UI 9의 순정 엣지 패널 바이너리를 이식한 것이 아니라, 동작·디자인을 참고해 독립적으로 구현한 앱입니다. 삼성 및 기기 제조사와 무관합니다.
- Music 패널은 Android MediaSession을 사용하므로 삼성 뮤직뿐 아니라 MediaSession을 지원하는 음악 앱이면 표시됩니다.
