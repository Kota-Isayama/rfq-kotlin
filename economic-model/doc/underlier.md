# CDM Underlier — 設計思想とモデルの読み方

**対象**：FINOS Common Domain Model（CDM）の商品モデルを読む開発者・金融商品設計者  
**確認日**：2026年12月3日  
**対象範囲**：主にCDM公式ドキュメント *Product Model* の `Underlier`、`Observable`、`Product`、`Payout`。

> **最初に結論**  
> `Underlier` は「このPayoutが対象とするものは何か」を表す共通の入口である。対象は **市場で観測できる資産・指数等 (`Observable`)** のこともあれば、**経済条件を持つ別の金融商品 (`Product`)** のこともある。この二つを選択できることで、既存の商品を別の商品の構成要素として再利用できる。`Underlier`そのものが支払額、行使規則、観測済み価格、決済方式をすべて表すわけではない。

## 1. なぜUnderlierを独立させるのか

CDMの金融商品は、基本的に次の責務を分けて組み立てる。

| 概念 | 答える問い | 例 |
|---|---|---|
| `Underlier` | **何を対象とするか？** | USD、株式、株価指数、金利スワップ |
| `Payout` | **対象に関して、どんな権利義務・経済効果があるか？** | 為替交換、クーポン、オプション行使時の権利 |
| `Price` / `PriceQuantity` / `Strike` | **価格・数量・権利行使価格はいくらか？** | 150 JPY/USD、100万USD |
| 観測・Fixingに関する規約 | **いつ・何を観測して判定や計算をするか？** | 指定日の為替Fixing、参照指数・ソース |
| `SettlementTerms`等 | **成立した義務をどう履行するか？** | 現物受渡、差金決済 |

**設計思想の核心は、対象の識別と、対象に対する契約上の操作を分離すること。** 同じUSDでも、FX Forwardの受渡対象、FX Optionの行使対象、別の契約の価格参照対象になり得る。契約ごとのロジックを`Cash`型そのものに埋め込むのではなく、`Payout`側で規定する。

これは公式ドキュメントの「商品を構成要素として合成できる」という説明に基づく整理である。上表の「何を対象とするか」等は、理解しやすくするための説明上の要約であり、CDMの属性定義をそのまま翻訳したものではない。

## 2. CDMの型構造

CDMの`Underlier`は、**`Observable`か`Product`のいずれか一方**を選ぶ choice（選択）型である。

```text
Underlier
├── Observable                 市場で価格等を観測する対象
│   ├── Asset                  保有・移転できる資産
│   │   ├── Cash               例：USD
│   │   └── ...                証券・コモディティ等
│   ├── Basket                 複数のObservableからなる集合
│   └── Index                  例：株価指数・参照指数
└── Product                    経済条件を持つ金融商品
    ├── TransferableProduct    資産とその経済条件
    └── NonTransferableProduct 例：二者間の金利スワップ
                                 └── EconomicTerms
                                     └── Payout(s)
```

### Observableとは

CDMの`Observable`は、**観測される「値」そのものではなく、価格等を観測する「参照対象」**である。

- `Asset`：保有・移転が可能な資産。価格を観測できるので`Observable`に含まれる。
- `Index`：観測できるが、それ自体を資産として受け渡すとは限らない指数。
- `Basket`：複数のObservableを束ねた参照対象。

例えば`Cash(USD)`という資産と「ある時点のUSD/JPY Fixing = 151.20」という観測結果は、別の概念である。

### Productとは

CDMでは`Product`は経済条件（`EconomicTerms`）を持つ。`NonTransferableProduct`は、例えば二者間スワップのように将来の権利義務を定義する契約商品である。

`Product`を`Underlier`にできることが重要で、**単なる値や資産ではなく、別の契約全体を対象にするオプション**もモデル化できる。

> **注意**：「Productという型は、いつでも現物で受け渡せる」という意味ではない。`NonTransferableProduct`のように、通常の資産のようには移転しない契約もある。

### `PriceQuantity`との参照関係

CDMのRosetta定義では、`Underlier`の`Observable`側に、`PriceQuantity -> observable`への参照先を示す`metadata address`が付いている。この仕組みは、**「何の価格・数量か」という参照対象と、Payoutが対象とするものを対応付ける**ためのモデル上の仕掛けである。

ただし、`Underlier`と`PriceQuantity`が同義というわけではない。`Underlier`は対象を選び、`PriceQuantity`はその対象に関する価格・数量の表現を担う。実際にどの属性をどこに格納・参照するかは、Payoutの型やCDMの参照規約に依存する。

## 3. なぜ`Observable`だけでは足りないのか

仮に`Underlier`が`Observable`に限定されていたとする。

- USD Callなら、`Cash(USD)`を指定すればよい。
- 株価指数連動なら、`Index`を指定すればよい。
- しかしSwaptionでは、**行使により締結する金利スワップそのもの**を表現したい。

Swaptionの対象は単一の金利指数やスワップレートの観測値だけではない。固定／変動レッグ、各種日付、名目元本、支払方向等を含む契約条件が必要になる。

そこでCDMは、`Product`を別の`Product`の`Underlier`に入れられるようにしている。これが**商品モデルの合成可能性（composability）**につながる。

```text
Swaption（外側のProduct）
└── EconomicTerms
    └── OptionPayout
        └── Underlier = Product
            └── NonTransferableProduct（金利スワップ）
                └── EconomicTerms
                    ├── InterestRatePayout（固定レッグ）
                    └── InterestRatePayout（変動レッグ）
```

この図は構造を説明する概念図であり、CDMの全属性や実際のJavaオブジェクト構築手順を示すものではない。

## 4. PayoutによってUnderlierの役割は変わる

`Underlier`は汎用的だが、**どんなUnderlierでも、どのPayoutにも無条件で使えるわけではない**。CDMはPayoutごとに用途や制約を設ける。

| Payout | Underlierの主な意味 | 注意点 |
|---|---|---|
| `OptionPayout` | 行使の対象となる資産・指数・商品 | `NonTransferableProduct`も対象にできる（Swaption等） |
| `SettlementPayout` | 売買・受渡・決済する対象 | 指数なら差金決済、非移転性の契約は現物受渡対象にしないなどの制限 |
| `PerformancePayout` | リターンを算定するための参照対象 | 事実上、価格等を観測する`Observable`の用途 |
| `AssetPayout` | 証券ファイナンス等で対象とする資産 | 属性は汎用`Underlier`ではなく、より狭い`Asset`型 |

重要なのは、**Underlierの意味を型名だけから決めないこと**。常に「どのPayoutの属性か」をあわせて読む。

## 5. 契約例で考える

### A. USD Call / JPY Put（European FX Option）

契約例：100万USDを150 JPY/USDで購入する権利。

```text
OptionPayout
  optionType: Call
  underlier: Observable -> Asset -> Cash(USD)
  strike: 150 JPY per USD
  exerciseTerms: European（行使日等）
  settlementTerms: 現物決済または差金決済の規約
```

このとき`Call`が表すのは、**UnderlierであるUSDを買う権利**。`Call`だけでUSDなのかJPYなのかは分からない。`Cash(USD)`とStrikeの単位（JPY/USD）を組み合わせて意味が定まる。

また、**UnderlierがCashであることと、現物決済であることは別**。差金決済でもUSDを行使対象とする契約はあり得る。観測するUSD/JPY Fixingの詳細は、必要に応じて観測・決済の規約と整合させる。

*これはCDMの型の意味に沿った概念上の構成例であり、CDM公式の唯一のFX Optionオブジェクト表現を保証するものではない。*

### B. FX Forward

```text
SettlementPayout
  underlier: Observable -> Asset -> Cash(USD)
  price: 150 JPY per USD
  quantity: 1,000,000 USD
  settlementTerms: 通貨受渡日や差金決済の規約
```

同じ`Cash(USD)`であっても、こちらは**オプションの権利ではなくFXの交換義務**を表す。CDM公式ドキュメントは、FX Spot/Forwardの`SettlementPayout`ではCash型のUnderlierを使うと説明している。

### C. Swaption

```text
OptionPayout
  underlier: Product -> NonTransferableProduct（Interest Rate Swap）
  exerciseTerms: 行使規約
  settlementTerms: 行使後の取扱い
```

ここではUnderlierが`Observable`ではなく`Product`になる。**Swap RateだけをUnderlierにするのとは意味が違う**。

### D. 株価指数連動の商品

```text
PerformancePayout
  underlier: Observable -> Index（株価指数）
  returnTerms: 株価指数の変化からリターンを定める規約
```

対象は指数の観測値であり、株価指数そのものを現物で引き渡すという意味ではない。

## 6. 間違えやすい点

1. **`Underlier` ≠ `Observable`**：ObservableはUnderlierの選択肢の一つ。別のProductも指定できる。
2. **`Observable` ≠ 観測済み市場価格**：Observableは参照対象を表す。Fixing値は別の情報。
3. **`Underlier` ≠ `Payout`**：Underlierは対象、Payoutはその対象に関わる権利義務を記述する。
4. **`Underlier` ≠ `SettlementTerms`**：何を対象にするかと、現物か差金かは別。
5. **`Underlier` ≠ 必ず現物で渡す資産**：IndexやNonTransferableProductが対象になる場合もある。
6. **汎用型の自由度 ≠ 全組合せが有効**：実際にはPayoutごとの条件・バリデーションで用途を絞る。

## 7. Kotlinで独自モデルを作るときの示唆

以下はCDMの公式仕様ではなく、CDMから読み取れる**実装上の設計指針**である。

- `Underlier`を「金融商品の対象を指す型」として、`Payout`とは分離する。
- `ObservableUnderlier`と`ProductUnderlier`を区別すると、物・指数を参照する商品と、別の契約を内包する商品を型で表現できる。ただし今扱わない対象まで先回りして追加する必要はない。
- `OptionPayout`は`OptionType`・`Underlier`・Strike・Exercise・Settlementの整合性を検証する側と考える。`Underlier`にCall/Putや決済方式を埋め込まない。
- FX Optionでは、例えば`underlier = Cash(USD)`、`optionType = CALL`、`strike = 150 JPY/USD`が整合するよう、**Underlierの通貨とStrikeの分母通貨**の関係を検証する。
- Swaptionに対応するときには、将来`ProductUnderlier`を設計し、参照先商品のEconomicTermsと行使・決済規約を検討する。

現在の`rfq-kotlin`では、`Underlier`は`ObservableUnderlier`を持つ一方、CDMの`Product`側に対応するUnderlierの具体型はまだ持っていない。これは現状の対応範囲がCDMより狭いということであり、直ちに問題ではない。

> **覚え方**  
> `Observable` = **観測できる対象**  
> `Product` = **契約上の経済条件を持つ商品**  
> `Underlier` = **どちらかをPayoutの対象として指定する入口**  
> `Payout` = **その対象に関して何が起きる契約か**

## 8. 一次資料・参照先

CDMの型・用途についての根拠は、主に以下の公式資料にある。設計思想の説明や商品例の一部は、これらを踏まえた解釈・説明用の構成例である。

- [FINOS CDM — Product Model / Underlier](https://cdm.finos.org/docs/product-model/#underlier)：choice型の構造、composability、Payout別の用途。
- [FINOS CDM — Product Model / Observable](https://cdm.finos.org/docs/product-model/#observable)：Asset / Basket / Indexの定義。
- [FINOS CDM — Product Model / Product](https://cdm.finos.org/docs/product-model/#product)：TransferableProduct / NonTransferableProductとEconomicTerms。
- [FINOS CDM — Product Model / SettlementPayout](https://cdm.finos.org/docs/product-model/#settlementpayout)：FX Spot/ForwardでのCash Underlierと決済上の制約。
- [FINOS CDM — Rosetta source repository](https://github.com/finos/common-domain-model)：正式なモデル定義のソース。
- [rfq-kotlin — Payout.kt](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/product/payout/Payout.kt)：Kotlin側の`Underlier` / `ObservableUnderlier`と具体Payout。
