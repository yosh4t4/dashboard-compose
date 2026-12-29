package local.dashboard.domain

private val NAMES = mapOf(
    "affenpinscher" to "アーフェンピンシャー", "african-wild" to "リカオン", "airedale" to "エアデールテリア", "akita" to "秋田犬", "appenzeller" to "アッペンツェラー",
    "australian-kelpie" to "オーストラリアンケルピー", "australian-shepherd" to "オーストラリアンシェパード", "bakharwal-indian" to "バカルワルドッグ", "basenji" to "バセンジー",
    "beagle" to "ビーグル", "bluetick" to "ブルーティッククーンハウンド", "bolognese" to "ボロニーズ", "borzoi" to "ボルゾイ", "bouvier" to "ブービエデフランダース",
    "boxer" to "ボクサー", "brabancon" to "ブリュッセルグリフォン", "briard" to "ブリアード", "buhund-norwegian" to "ノルウェジアンブーフント",
    "bulldog-boston" to "ボストンテリア", "bulldog-english" to "ブルドッグ", "bulldog-french" to "フレンチブルドッグ",
    "bullterrier-staffordshire" to "スタッフォードシャーブルテリア", "cattledog-australian" to "オーストラリアンキャトルドッグ", "cavapoo" to "キャバプー",
    "chihuahua" to "チワワ", "chinook" to "チヌーク", "chippiparai-indian" to "チッピパライ", "chow" to "チャウチャウ", "clumber" to "クランバースパニエル",
    "cockapoo" to "コッカプー", "collie-border" to "ボーダーコリー", "coonhound" to "クーンハウンド", "corgi-cardigan" to "コーギー・カーディガン",
    "cotondetulear" to "コトンドテュレアール", "dachshund" to "ダックスフンド", "dalmatian" to "ダルメシアン", "dane-great" to "グレートデーン",
    "danishswedish-farmdog" to "デニッシュスウェディッシュファームドッグ", "deerhound-scottish" to "スコティッシュディアハウンド", "dhole" to "ドール", "dingo" to "ディンゴ",
    "doberman" to "ドーベルマン", "elkhound-norwegian" to "ノルウェジアンエルクハウンド", "entlebucher" to "エントレブッハー", "eskimo" to "エスキモードッグ",
    "finnish-lapphund" to "フィニッシュラップフンド", "frise-bichon" to "ビションフリーゼ", "gaddi-indian" to "ガディドッグ", "german-shepherd" to "ジャーマンシェパード",
    "greyhound-indian" to "インディアングレーハウンド", "greyhound-italian" to "イタリアングレーハウンド", "groenendael" to "グローネンダール", "havanese" to "ハバニーズ",
    "hound-afghan" to "アフガンハウンド", "hound-basset" to "バセットハウンド", "hound-blood" to "ブラッドハウンド", "hound-english" to "イングリッシュフォックスハウンド",
    "hound-ibizan" to "イビザンハウンド", "hound-plott" to "プロットハウンド", "hound-walker" to "ウォーカーハウンド", "husky" to "ハスキー", "keeshond" to "キースホンド",
    "kelpie" to "ケルピー", "kombai" to "コンバイ", "komondor" to "コモンドール", "kuvasz" to "クーバース", "labradoodle" to "ラブラドゥードル",
    "labrador" to "ラブラドールレトリバー", "leonberg" to "レオンベルガー", "lhasa" to "ラサアプソ", "lundehund-norwegian" to "ノルウェジアンルンデフンド",
    "malamute" to "アラスカンマラミュート", "malinois" to "マリノア", "maltese" to "マルチーズ", "mastiff-bull" to "ブルマスティフ", "mastiff-english" to "マスティフ",
    "mastiff-indian" to "インディアンマスティフ", "mastiff-tibetan" to "チベタンマスティフ", "mexicanhairless" to "メキシカンヘアレスドッグ", "mix" to "ミックス",
    "mountain-bernese" to "バーニーズマウンテンドッグ", "mountain-swiss" to "グレータースイスマウンテンドッグ", "mudhol-indian" to "ムドールハウンド", "mudi" to "ムーディ",
    "newfoundland" to "ニューファンドランド", "otterhound" to "オッターハウンド", "ovcharka-caucasian" to "コーカシアンシェパード", "papillon" to "パピヨン",
    "pariah-indian" to "インディアンパリアドッグ", "pekinese" to "ペキニーズ", "pembroke" to "コーギー・ペンブローク", "pinscher-miniature" to "ミニチュアピンシャー",
    "pitbull" to "ピットブル", "pointer-german" to "ジャーマンポインター", "pointer-germanlonghair" to "ジャーマンロングヘアードポインター", "pomeranian" to "ポメラニアン",
    "poodle-medium" to "ミディアムプードル", "poodle-miniature" to "ミニチュアプードル", "poodle-standard" to "スタンダードプードル", "poodle-toy" to "トイプードル",
    "pug" to "パグ", "puggle" to "パグル", "pyrenees" to "グレートピレニーズ", "rajapalayam-indian" to "ラージャパーラヤム", "redbone" to "レッドボーンクーンハウンド",
    "retriever-chesapeake" to "チェサピークベイレトリバー", "retriever-curly" to "カーリーコーテッドレトリバー", "retriever-flatcoated" to "フラットコーテッドレトリバー",
    "retriever-golden" to "ゴールデンレトリバー", "ridgeback-rhodesian" to "ローデシアンリッジバック", "rottweiler" to "ロットワイラー", "rough-collie" to "ラフコリー",
    "saluki" to "サルーキ", "samoyed" to "サモエド", "schipperke" to "スキッパーキ", "schnauzer-giant" to "ジャイアントシュナウザー",
    "schnauzer-miniature" to "ミニチュアシュナウザー", "segugio-italian" to "セグージョイタリアーノ", "setter-english" to "イングリッシュセター",
    "setter-gordon" to "ゴードンセター", "setter-irish" to "アイリッシュセター", "sharpei" to "シャーペイ", "sheepdog-english" to "オールドイングリッシュシープドッグ",
    "sheepdog-indian" to "インディアンシープドッグ", "sheepdog-shetland" to "シェットランドシープドッグ", "shiba" to "柴犬", "shihtzu" to "シーズー",
    "spaniel-blenheim" to "ブレナムスパニエル", "spaniel-brittany" to "ブリタニースパニエル", "spaniel-cocker" to "コッカースパニエル",
    "spaniel-irish" to "アイリッシュウォータースパニエル", "spaniel-japanese" to "狆", "spaniel-sussex" to "サセックススパニエル",
    "spaniel-welsh" to "ウェルシュスプリンガースパニエル", "spitz-indian" to "インディアンスピッツ", "spitz-japanese" to "日本スピッツ",
    "springer-english" to "イングリッシュスプリンガースパニエル", "stbernard" to "セントバーナード", "terrier-american" to "アメリカンスタッフォードシャーテリア",
    "terrier-andalusian" to "アンダルシアンテリア", "terrier-australian" to "オーストラリアンテリア", "terrier-bedlington" to "ベドリントンテリア",
    "terrier-border" to "ボーダーテリア", "terrier-boston" to "ボストンテリア", "terrier-cairn" to "ケアーンテリア", "terrier-dandie" to "ダンディディンモントテリア",
    "terrier-fox" to "フォックステリア", "terrier-irish" to "アイリッシュテリア", "terrier-kerryblue" to "ケリーブルーテリア", "terrier-lakeland" to "レークランドテリア",
    "terrier-norfolk" to "ノーフォークテリア", "terrier-norwich" to "ノーリッチテリア", "terrier-patterdale" to "パターデールテリア",
    "terrier-russell" to "ジャックラッセルテリア", "terrier-scottish" to "スコティッシュテリア", "terrier-sealyham" to "シーリハムテリア", "terrier-silky" to "シルキーテリア",
    "terrier-tibetan" to "チベタンテリア", "terrier-toy" to "トイテリア", "terrier-welsh" to "ウェルシュテリア", "terrier-westhighland" to "ウエストハイランドホワイトテリア",
    "terrier-wheaten" to "ウィートンテリア", "terrier-yorkshire" to "ヨークシャーテリア", "tervuren" to "タービュレン", "vizsla" to "ビズラ",
    "waterdog-spanish" to "スパニッシュウォータードッグ", "weimaraner" to "ワイマラナー", "whippet" to "ウィペット", "wolfhound-irish" to "アイリッシュウルフハウンド",
)

private val BREED = Regex("""/breeds/([a-z]+)(?:-([a-z]+))?/""")

/** Japanese breed name from a Dog API image URL (…/breeds/<breed>[-<variety>]/<file>), or "" when it has none. */
fun breedName(url: String): String {
    val (breed, variety) = BREED.find(url)?.destructured ?: return ""
    // A breed added later has no Japanese name yet: show the English one, "hound-afghan" as "Afghan Hound".
    return NAMES[if (variety.isEmpty()) breed else "$breed-$variety"]
        ?: listOf(variety, breed).filter { it.isNotEmpty() }.joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
}
