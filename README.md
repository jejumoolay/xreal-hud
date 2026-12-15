# AR 글라스 HUD

XREAL Air 2 같은 영상 출력형 글라스를 로키드 AI 글라스처럼 쓰게 해 주는 안드로이드 앱이에요.
폰을 글라스에 USB-C로 연결하면 폰 화면이 안경에 미러링돼요. 이 앱은 **완전히 검은 배경에 밝은 글자만** 띄우는데,
글라스에서는 검은색이 투명하게 보여서 현실 위에 자막이 떠 있는 것처럼 보여요.

## 기능

| 모드 | 하는 일 |
|---|---|
| **비서** | 마이크를 누르고 말하면, 말을 멈출 때 Gemini가 2~3문장으로 답해요. 직접 입력도 돼요. |
| **번역** | 들리는 말을 실시간 번역 자막으로 보여줘요. "듣기" 버튼으로 내 말(한국어)과 상대 말(외국어)을 바꿔요. |
| **프롬프터** | 원고를 띄우고, 읽는 위치를 음성으로 따라가요. 자동 스크롤도 돼요. |

글자 크기(A−/A+)와 색(초록·흰색·노랑·하늘색)을 바꿀 수 있고, 설정은 폰에 저장돼요.

## 설치

1. [Releases](../../releases/latest)에서 최신 `xreal-hud-v*.apk`를 폰에서 내려받아요.
2. 열어서 설치해요. 처음이면 "출처를 알 수 없는 앱 설치"를 허용해야 해요.
3. 앱을 열고 ⚙ 설정에 **Gemini API 키**를 넣어요. 키는 [Google AI Studio](https://aistudio.google.com/apikey)에서 무료로 받을 수 있어요.
4. 처음 마이크를 누를 때 마이크 권한을 허용해요.

음성 인식은 폰에 내장된 Google 음성 인식을 써요. 번역 모드에서 외국어를 들으려면 Google 앱의 음성 언어 팩이 필요할 수 있어요.

## 업데이트

앱을 열 때 이 저장소의 최신 Release를 확인하고, 새 버전이 있으면 오른쪽 위에 "업데이트" 버튼이 떠요.
누르면 브라우저에서 새 APK가 내려받아지고, 열어서 설치하면 기존 설정을 그대로 둔 채 업데이트돼요.

## 새 버전 내보내기 (개발자용)

`v`로 시작하는 태그를 올리면 GitHub Actions가 APK를 빌드해서 Release에 올려요.

```bash
git tag v1.0.1
```

```bash
git push origin v1.0.1
```

또는 GitHub의 **Actions → Build & Release APK → Run workflow**에서 버전을 입력해도 돼요.

### 서명 키

업데이트가 설치되려면 모든 버전이 **같은 서명 키**로 서명돼야 해요. 키는 저장소에 넣지 않고 Actions 시크릿에 둬요.

| 시크릿 | 내용 |
|---|---|
| `KEYSTORE_BASE64` | `release.jks`를 base64로 인코딩한 값 |
| `KEYSTORE_PASSWORD` | 키스토어 비밀번호 |
| `KEY_ALIAS` | 키 별칭 |
| `KEY_PASSWORD` | 키 비밀번호 |

키를 잃어버리면 기존 앱 위에 업데이트할 수 없어요(지우고 새로 설치해야 해요). 키스토어 파일과 비밀번호는 따로 안전하게 보관하세요.

## 구조

- `app/src/main/assets/index.html` — HUD 화면 전체 (HTML/CSS/JS 한 파일)
- `app/src/main/java/kr/xrealhud/app/MainActivity.java` — 전체 화면 WebView, 음성 인식 브리지(`Native`), 화면 꺼짐 방지
- `.github/workflows/release.yml` — 태그를 올리면 APK 빌드·Release
