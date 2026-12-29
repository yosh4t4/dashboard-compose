# ダッシュボード (Jetpack Compose版)

古いAndroidタブレットを、時計・天気・予定を常時表示する画面として使うためのアプリです。画面は日本語です。

| 横向き | 縦向き |
|---|---|
| ![横向きの画面](docs/landscape.png) | ![縦向きの画面](docs/portrait.png) |

画面の予定とゴミの曜日は架空のもので、犬の写真は[Wikimedia CommonsのCC0の写真](https://commons.wikimedia.org/wiki/File:Fawn_and_white_Welsh_Corgi_puppy_standing_on_rear_legs_and_sticking_out_the_tongue.jpg)です。

## 表示するもの

| 項目 | 内容 |
|---|---|
| 時計・日付 | 土日祝日は曜日を赤で表示し、祝日は名前も表示 |
| 天気 | 今の天気と、今日から7日分の最高・最低気温、降水確率。30分ごとに更新 |
| 予定 | iCal形式のカレンダーを、予定がない日も含めて7日分。15分ごとに更新 |
| ゴミの日 | 燃えるゴミは毎週の曜日、燃えないゴミは毎月の第何週の曜日で設定。最初は未設定 |
| 犬の写真 | 30分ごと、またはタップで別の写真に変わり、下に犬種名を表示 |

天気は横に、予定は縦にスクロールできます。30秒触らないと今日の表示に戻ります。夜は設定した時間帯だけ画面を暗くし、触れると30秒明るくなります。

通信できないときは、最後に取得した内容を表示し、約2分おきに再試行します。まだ一度も取得していない欄には、読み込み中か失敗かを表示します。

## 導入

Android 8.0以降が対象です。Android SDK 36とJDK 17以降を用意し、端末をUSBデバッグで接続します。

```bash
./gradlew :app:assembleRelease
```

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

リリース版は、手元の端末に入れる前提で、ビルドしたパソコンのデバッグ用の鍵で署名します。配布する場合は自分の署名鍵に変えてください。

## 設定

画面右下の「設定」で、天気の場所、カレンダーのURL、ゴミの曜日、暗くする時間帯を変えられます。

Googleカレンダーの場合は、パソコンのブラウザでカレンダーの設定を開き、「iCal形式の非公開URL」を登録します。**このURLを知っている人は誰でも予定を読めるので、他人に教えないでください。** URLと予定は端末のアプリ専用の領域に保存し、画面の設定欄以外には表示しません。

![設定画面](docs/settings.png)

## 構成 (MVVM)

```
ui/      画面 (Compose) と ViewModel。画面は StateFlow を表示し、操作を ViewModel に伝えるだけ
data/    Repository。天気・予定・犬の写真・設定の取得と保存
domain/  Android に依存しない計算。iCal の読み取り、祝日、ゴミの日、犬種名、天気の種類
```

- `DashboardViewModel`: 表示する状態、更新の間隔、失敗時の再試行、夜間の減光
- `SettingsViewModel`: 設定画面の入力中の値、場所の検索、入力の確認
- `Theme`: Material 3の配色と文字の段階。常時表示でまぶしくないよう、暗い配色に固定
- `DashboardApp`: Repositoryを1つずつ作り、ViewModelに渡す

## テスト

```bash
./gradlew :app:testDebugUnitTest
```

iCalの読み取りは、以前のWebView版に無作為な1500件の予定を計算させた結果 (`app/src/test/resources/ics-golden.json`) と照合します。ViewModelは、偽の通信と時計を使って、更新の間隔、オフラインでの起動、夜間のタップなどを確認します。Composeの画面は自動テストの対象外です。

## 制約

- 祝日は現在の法律の規則で計算するため、臨時の変更には対応しません
- ゴミの日は、年末年始などの収集の休みには対応しません
- iCalの繰り返しは、日・週・月・年の一般的な指定に対応します

## データの提供元

- 天気: [Weather data by Open-Meteo.com](https://open-meteo.com/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/))。気温を整数に丸め、天気の種類を日本語とアイコンに置き換えて表示しています。上の画面の画像にも、このデータが含まれます。無料のAPIは[非営利の利用に限られます](https://open-meteo.com/en/terms)
- 犬の写真: [Dog API](https://dog.ceo/dog-api/)。写真ごとの権利は明らかでないため、このリポジトリには含めていません

## ライセンス

[MIT](LICENSE)。アプリが実行時に取得する天気データと犬の写真は対象外で、それぞれの提供元の条件に従います。
