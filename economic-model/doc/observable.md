# CDM Observable — 設計思想・型構造・観測値との違い

**対象読者**：FINOS Common Domain Model（CDM）の商品モデルを読む開発者、金融商品の契約条件をモデリングする担当者  
**確認日**：2026年12月3日  
**主な参照仕様**：FINOS CDM公式ドキュメント *Product Model*（表示バージョン7.0.0）、*Event Model*。古いCDMバージョンには異なる`Observable`の構造があるため、以下は現行ドキュメントの構造を基準とする。

> **まず覚えること**  
> `Observable`は**市場で値を観測するために参照する対象**である。`Observable`そのものが観測値を保持するわけではない。また、`Observable`は必ずしも所有・引渡し可能な資産ではない。CDMは`Asset`・`Basket`・`Index`を共通の「価格等を観測する対象」として扱う。

## 1. なぜObservableという概念が必要なのか

金融商品の経済効果は、契約に書かれた対象の将来の価格、金利、指数値などに依存することが多い。

- USDの価値を参照するFX Option
- TONAを参照してクーポンを計算する変動金利スワップ
- 株価指数の騰落率に応じた金額を支払うエクイティ商品
- 複数の株式を組み合わせたバスケットの価値に連動する商品

これらを商品ごとに別々の「参照対象」構造で実装すると、価格・指数などの識別と契約上の計算規約が混ざりやすい。そこでCDMは、価格等を観測する対象を`Observable`として共通化する。

ここでの分離は、**「何の値を参照するか」と「その値を用いて何を支払い、いつ何が起こるか」を別にする**ことである。

この説明はCDMの公式な`Observable`定義と商品モデル全体から導いた設計上の解釈であり、CDMがその言葉で設計原則を列挙しているわけではない。

## 2. CDMの型構造

CDMの`Observable`は、次のいずれかを選ぶ**choice型**である。

```text
Observable
├── Asset
│   ├── Cash
│   ├── Commodity
│   ├── DigitalAsset
│   └── Instrument
├── Basket
└── Index
```

上記`Asset`の内訳は、参照したCDM Product Model（7.0.0）に掲載されているもの。歴史的なCDMのバージョンでは、型の分類・名称が異なる場合がある。

| 選択肢 | 何を表すか | 例 | 重要な特徴 |
|---|---|---|---|
| `Asset` | 保有・移転可能なものを観測対象とする | USDというCash、個別の証券・商品 | **移転可能**という性質と、**価格が観測可能**という性質を両方持つ |
| `Basket` | 複数のObservableを組み合わせた観測対象 | 複数銘柄の株式バスケット | 識別子や、必要に応じて構成比率を持つ |
| `Index` | 標準化された方法で追跡する価格・レート・評価値の指標 | TONA、FXレート指数、株価指数 | **指数自体を所有・引き渡せるとは限らない** |

公式モデルでは`Asset`、`Basket`、`Index`は共通の識別情報を扱えるよう、`AssetBase`を共通基盤として使用する。`Index`には`IndexBase`もある。ただし、**共通の基底型を持つことと、すべてが`Asset`という選択肢に含まれることは別**である。`Observable`の選択肢は明示的に3つに分かれている。

### 2.1 AssetもObservableである理由

`Asset`が観測対象に含まれるのは、**受渡し可能な資産の価格も、別の金融商品のペイオフを決める参照値になり得る**からである。

例えば、`Cash(USD)`はUSDという通貨資産を表す。USD/JPYのレートを参照する契約では、その資産の価格をJPY建てで捉えることができる。ただし、`Cash(USD)`自体に「USD/JPY = 151.20」という時点付きの値が格納されるわけではない。

### 2.2 IndexをAssetと分ける理由

`Index`は、参照用に計算・公表・識別される価格や金利等を表す。金利指数のTONAや株価指数は、契約が参照する値を持つが、指数そのものを現物として受け渡す対象ではない。

したがって、`Index`の契約上の役割は基本的に**値の参照**である。「指数を参照する契約が成立した」ということと、「その指数に相当する資産を受け渡す」ということを混同しない。

### 2.3 Basketを独立させる理由

`Basket`は、複数のObservableの集まりを1つの観測対象として扱う。個々の株式の価格ではなく、それらを組み合わせた価値やリターンを参照するときに役立つ。

`Basket`と`Index`は、複数の対象に基づく数値という点では似ている。しかし`Basket`は**構成するObservableの集合と比率**をモデル化する発想であり、`Index`は**定義された指数・指標そのものを参照する**発想である。どちらを使用するかは、契約が実際に何を参照するかに従う。

## 3. ObservableとObservationとResetは異なる

CDMで特に間違えやすいのは、これらの混同である。

| 概念 | 答える問い | 保持する情報の例 |
|---|---|---|
| **`Observable`** | 何を観測するのか？ | TONA、USDというCash、ある株価指数 |
| **観測規約・日付** | いつ、どの方法・ソースの値を使うのか？ | Fixing Date、観測日調整、参照ソース |
| **`Observation`** | その観測により、実際に何が得られたか？ | 観測識別情報、`observedValue: Price` |
| **`Reset`** | 観測結果がこの契約ではどの値として、いつから有効になるか？ | `resetValue: Price`、`resetDate`、参照した`Observation` |
| **`Payout`** | その値を使ってどのような経済効果を発生させるのか？ | 変動金利支払、オプションの権利義務 |

CDMのEvent Modelでは、`Observation`は取引から独立した市場観測を保持し、`Reset`はそれを**特定の取引に適用した結果**を保持する。`Reset`は複数の`Observation`を参照できるので、例えば日次観測値から複利金利を決める状況も表せる。

```text
契約の定義                                     観測・契約状態の更新

Observable（TONA）  ── 参照 ──> 観測規約
                                         │
                                         ▼
                                Observation（観測された値）
                                         │
                                         ▼
                                Reset（この取引への適用値）
                                         │
                                         ▼
                                Payoutの金額計算
```

これは概念図であって、CDMの関数呼出し順序や実行エンジンの実装を示すものではない。

### 例：TONA参照の金利スワップ

1. 契約では`Index`としてTONAを参照する。
2. 対象期間・観測日・公表値の取扱いは、契約の金利決定規約で定める。
3. 各日の観測が`Observation`として得られる。
4. 契約がその観測結果を用いて適用金利を決めると、`Reset`が表す情報になる。
5. `InterestRatePayout`は、Notional・日数計算・利率等を使って支払額を定める。

ここでは**TONAという参照対象と、その日のTONAの数値とは別オブジェクト**であることが核心である。

## 4. FX Optionでの使い分け

例えば「100万USDを150 JPY/USDで買う権利」を考える。

```text
OptionPayout
├── optionType: Call
├── underlier: Observable → Asset → Cash(USD)
├── strike: 150 JPY/USD
├── exerciseTerms: European
└── settlementTerms: Physical / Cash
```

ここでの`Cash(USD)`は**権利行使の対象となる通貨**である。一方、権利行使判定や差金決済で参照する市場レートは、契約が指定したUSD/JPYの市場値・指数・Fixing規約等によって決める。

- `Cash(USD)`：対象資産としてのUSD。
- `Index`（FXレートを表す指標を参照する場合）：契約で参照する為替の指標。
- `Observation`：所定の観測で取得した値。
- `Strike`：契約上あらかじめ定められた行使価格。

**「USDをUnderlierにしたから、どの市場・どの時刻のUSD/JPYを参照するかまで自動的に決まる」とは限らない。** これらは別の契約条件で確認する必要がある。

なお、この構造はCDMの型の意味に沿う説明用の例であり、FX Optionのすべての契約に対する唯一の構築方法を意味しない。

## 5. Observableは何を担当しないのか

次の情報は、`Observable`自体の責務と区別する。

- **時点付きの値そのもの**：その観測結果は`Observation`等で扱う。
- **観測を実行するアルゴリズム・データ配信機構**：Observableがネットワークアクセスや購読処理を持つわけではない。
- **契約上の支払額・権利行使規約**：`Payout`やその他の契約条件で扱う。
- **現物か差金かの決済方法**：`SettlementTerms`側の役割である。
- **複数の観測値を契約に適用するロジック**：Fixing・Aggregation・Reset等の規約や処理の役割である。

この責務分離によって、同じ観測対象を複数の商品で共有でき、商品ごとに異なる観測規約や計算を持たせられる。

## 6. PriceQuantityとの関係

CDMの`PriceQuantity`には`observable`という任意属性がある。これは**その価格・数量が何に対応するか**を示すための情報である。

例えばエクイティスワップのリターンレッグなら、同じ枠組みで以下を関連付けられる。

```text
PriceQuantity
├── observable: 対象の株式
├── quantity: 株数
└── price: 株価
```

一方、固定利率のレッグでは、価格が既に固定されているため、`PriceQuantity.observable`を指定しない場合もある。すべての`PriceQuantity`が必ずObservableを持つわけではない。

また、`Underlier`が参照する`Observable`と、`PriceQuantity`が参照する`Observable`は、CDMのメタデータによって対応付けられる場合がある。しかし**`Observable`と`PriceQuantity`は同一概念ではない**。

## 7. Kotlin独自モデルでの対応

以下はCDMの仕様そのものではなく、`rfq-kotlin`の現行コードに照らした設計上の整理である。

```kotlin
sealed interface Observable

sealed interface Asset : Observable
sealed interface Index : Observable

// 例
// Cash(Currency.USD) : Asset
// RateIndex.JPY_TONA : Index
// ForeignExchangeRateIndex(...) : Index
```

現行のKotlinモデルは、`Observable`を`Asset`と`Index`で構成し、`Cash`、`Security`、`RateIndex`、`ForeignExchangeRateIndex`などを具体型としている。CDMの`Basket`に相当する具体型はまだない。

また、Kotlinの`ObservableValue(observable)`は**契約内で観測対象を値として参照するための式**であり、その時点の市場値を格納するオブジェクトではない。`Trigger`が`ObservableValue`と閾値を組み合わせても、判定に必要な市場値は別途与える必要がある。

| 項目 | 現行Kotlinの扱い | 留意点 |
|---|---|---|
| `Asset` / `Index` | `Observable`を継承 | CDMの核心的な区別を保っている |
| `Basket` | 未実装 | 商品要件が出てから追加可能 |
| 市場値の実体 | `Observable`とは別に扱う想定 | `Observation` / `Reset`のCDM相当モデルは別途検討 |
| `ObservableValue` | `ValueExpression`の一種 | CDMの`Observation`と同名・同義ではない |
| `Cash(USD)`とFX指数 | 異なるObservableの具体型 | 資産対象とレート参照を混同しない |

**実装上の指針**としては、`Observable`にFixing取得処理やCashflow計算ロジックを持たせず、参照対象の特定に責務を絞るのが自然である。これはCDMの構造からの設計上の推論であり、Kotlin実装に対する追加の強制仕様ではない。

## 8. よくある誤解と覚え方

| 誤解 | 正しい理解 |
|---|---|
| `Observable`とは市場データの数値である | **何を観測するかという参照対象**である |
| `Observable`はすべて資産である | **Asset / Basket / Indexの選択型**である |
| `Index`はそのまま現物決済できる | 指数は値の参照対象であり、現物受渡可能とは限らない |
| `Basket`と`Index`は同義である | 一方は構成要素の集合、もう一方は定義された指標の参照 |
| `Observable`がFixing日を決める | Fixing日等は別の観測・契約規約で定める |
| `Underlier`は常に`Observable`である | Underlierは`Observable`または`Product`を選択できる |

> **覚え方**  
> `Observable` = **何の値を見るか**  
> `Observation` = **実際に何が観測されたか**  
> `Reset` = **その観測が、この契約でどう確定したか**  
> `Payout` = **それによって何を支払うか**

## 9. 一次資料

1. [FINOS CDM — Product Model / Asset・Index・Observable](https://cdm.finos.org/docs/product-model/#observable)：`Observable`の選択型、Asset / Basket / Indexの役割、共通識別情報。
2. [FINOS CDM — Event Model / Reset](https://cdm.finos.org/docs/event-model/#reset)：`Observation`と`Reset`の定義、複数の観測値と適用日。
3. [FINOS CDM — Product Model / PriceQuantity](https://cdm.finos.org/docs/product-model/#pricequantity)：価格・数量とObservableの関係。
4. [FINOS CDM — Product Model / Underlier](https://cdm.finos.org/docs/product-model/#underlier)：`Observable`と`Product`が選択肢になる理由。
5. [FINOS CDM — Rosettaソース](https://github.com/finos/common-domain-model)：型と条件の一次定義。
6. [rfq-kotlin — Observable.kt](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/observable/Observable.kt)、[Index.kt](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/observable/Index.kt)、[ValueExpression.kt](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/observable/ValueExpression.kt)：独自モデルの具体型と参照式。
