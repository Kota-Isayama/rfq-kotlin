# KnockOutProvision — ドメインモデル仕様と契約例

## 1. この文書の目的

この文書は、金融商品の契約条件を表現するKotlin Economic Modelにおける **`KnockOutProvision`（KO条項）** の意味、関連するデータ構造、不変条件、代表的な契約例、未定義の振る舞いを説明する。

対象読者は、このモデルを初めて読む開発者、設計レビュー担当者、金融商品の契約条件をシステムに取り込む担当者である。契約の解釈に必要な背景から説明し、実装済みのKotlin型と、仕様上必要だが未実装の項目を区別する。

ここでいう **Knock-Out（KO）** とは、契約で定めた観測条件または累積条件が成立したときに、指定された権利義務の将来分を早期終了させる仕組みである。契約で定めるKO条件、KOが効力を持つ日、すでに発生した支払の扱い、Target到達回の調整は別の論点として扱う。

本モデルは、CDM（Common Domain Model）の概念を参考にした独立した契約モデルであり、CDMまたはFpMLの全仕様との互換性を保証するものではない。

> **実装状況について**：以下の「現行実装」は、2026年12月2日時点で確認した [`rfq-kotlin`](https://github.com/Kota-Isayama/rfq-kotlin) のEconomic Modelを指す。「仕様上の構造」はモデルが保持すべき契約情報を指し、必ずしも現行コードで構築・評価できるとは限らない。数値を伴う商品例は、特に明記しない限り設計検証用の仮想契約である。

## 2. 基本的な考え方

モデルは次の5つの概念を分離する。

| 概念 | 役割 | 主な型 |
|---|---|---|
| 当初契約 | 契約に書かれた経済的権利義務を保持する | `EconomicTerms`、`Payout` |
| KO成立条件 | どの観測値・累積値が、どの条件を満たしたらKOするか | `KnockOutCondition` |
| KO適用範囲 | KOによって将来分が終了するPayoutの範囲 | `affectedPayoutIds` |
| KO時の取扱い | Target到達回、経過利息、支払日などの規約 | `TerminationEffect` |
| 実現する経済効果 | 実際に残る期間、支払・受渡義務、Cashflow | 後続の解決処理で生成する結果 |

**当初契約のPayoutは、KOが発生しても書き換えない。** 当初契約、観測結果、KO規約を入力として、その時点で有効な権利義務やCashflowを別途解決する。

また、経済的なPayoffが同じであっても、契約形態が異なれば別のPayout構成を保持する。例えば、FX決済義務として契約されたものを、Pricingの都合だけでCall/Putの契約へ置き換えない。

### 2.1 全体構造

```text
EconomicTerms
  ├── payouts: List<Payout>
  │     ├── Payout A
  │     ├── Payout B
  │     └── Payout C    （KO対象外でもよい）
  │
  └── knockOutProvision: KnockOutProvision?
        ├── condition: KnockOutCondition
        │     ├── BarrierTriggerCondition
        │     └── TargetCondition
        │           └── TargetAccumulationRule
        │                 ├── CountTarget
        │                 └── AmountTarget
        ├── terminationDateRule: TerminationDateRule
        ├── affectedPayoutIds: Set<PayoutId>  （仕様上の属性、未実装）
        └── effects: Set<TerminationEffect>
              ├── TargetSettlementTreatment
              ├── PayAccruedInterest
              └── WaiveAccruedInterest
```

`EconomicTerms`が保持する全PayoutがKOの対象になるわけではない。KO対象の範囲は**明示的なPayout IDの集合**によって定義する。

### 2.2 現行のKotlinコードとの対応

| 型・属性 | 実装状態 | 備考 |
|---|---|---|
| `EconomicTerms(payouts, knockOutProvision)` | 実装済み | Payoutの非空・ID一意性を検証 |
| `KnockOutProvision(condition, terminationDateRule, effects)` | 実装済み | 条件別のTreatment件数制約あり |
| `BarrierTriggerCondition`、`TargetCondition` | 実装済み | 異なるKO成立条件 |
| `CountTarget`、`AmountTarget` | 実装済み | Countと通貨建てTarget |
| `TargetSettlementTreatment`、`AccruedInterestTreatment` | 実装済み | 経過利息Treatmentの参照先・重複検証あり |
| `KnockOutProvision.affectedPayoutIds` | **未実装** | KO対象のPayout ID集合を保持する仕様 |
| EXACT調整対象の導出・Cashflow解決 | **未実装** | 対応する商品構成・契約規約も部分的に未定義 |
| `OptionPayout`、Premium専用Payout | **未実装** | 本文のOption/Premiumは将来の契約例 |

コード参照：[`EconomicTerms.kt`](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/product/EconomicTerms.kt)、[`KnockOutProvision.kt`](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/product/termination/KnockOutProvision.kt)、[`TerminationEffect.kt`](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/product/termination/TerminationEffect.kt)。

## 3. KOの条件

### 3.1 BarrierTriggerCondition

`BarrierTriggerCondition(triggerEvent)`は、ある観測値と閾値の比較からKO成立を判定する。

例：所定の観測日にUSD/JPYのFixingが160以上ならKOする。

`TriggerEvent`は観測条件と日付列を保持する。観測された値、判定結果、すでに成立したKO状態そのものを契約条件として保持するわけではない。

Barrier型KOには`TargetSettlementTreatment`を指定できない。

### 3.2 TargetCondition

`TargetCondition(target)`は、複数の観測にわたって蓄積した値がTargetに到達することでKOする。

`TargetAccumulationRule`には2つの具体型がある。

**CountTarget**

- `observationSchedule: DateSchedule`：判定対象となる予定観測日。
- `qualifyingCondition: Trigger`：その回を累積に数える条件。
- `targetCount: Int`：必要な成立回数（正の整数）。

例：USD/JPYが160以上となった観測回が累計3回になればKOする。Payoutの本数を数えるわけではない。`CountTarget`でEXACTをどう解釈するかは未定義である。

**AmountTarget**

- `observationSchedule: DateSchedule`：Target寄与を計算する予定観測日。
- `contributionRule: FxDifferenceContribution`：各回の寄与額を算定する規則。
- `targetAmount: Measure<Currency>`：目標金額（厳密に正）。

`FxDifferenceContribution`は、`ForeignExchangeRateIndex`、独自の`strike`、独自の`notional`、`FxDifferencePart`を持つ。FX差額の正部分を用いる場合、例えば

$$
c_i=\max(S_i-K_i,0)\,N_i,\qquad A_n=\sum_{i=1}^n c_i
$$

と表せる。ここで`S_i`はUSD/JPY、`K_i`はTarget用Strike（JPY/USD）、`N_i`はTarget用Notional（USD）、`c_i`と`A_n`はJPY建てである。逆方向の正部分を用いる規則も存在する。

**Targetに使うStrike・NotionalはPayoutのStrike・Notionalとは独立している。** そのため、Target累積値をPayoutの実際の受払額から自動導出するとは限らない。

現行の`FxDifferenceContribution`では`strike`と`notional`を`OrdinalBasedSchedule`で表す。OrdinalはTargetの予定観測回を1始まりで数え、KO後も当初の回番号を付け直さない。

**累積値の単位に関する制約：** 現行の`AmountTarget`は通貨建て金額をTargetとする。`max(S_i-K,0)`のようにFXレート差（ポイント）だけを累積する契約は、単位の意味を保存したまま表現する方法が未定義である。

## 4. KO対象Payoutの範囲

### 4.1 affectedPayoutIdsの意味

`KnockOutProvision.affectedPayoutIds: Set<PayoutId>`は、KOが成立した結果として、**将来の権利義務が終了するPayoutの集合**を指定する。

例えば次の契約では、AとBのみがKO対象であり、Cは独立して存続する。

```text
EconomicTerms.payouts            = [A, B, C]
KnockOutProvision.affectedPayoutIds = {A, B}
```

- A：JPY建てDigital Coupon
- B：USD建てDigital Coupon
- C：同じ観測日を使うが、KO条項には従わない別のCoupon

Cの観測日やPayout型がA・Bと一致していても、KO対象へ自動追加しない。

Premiumや別の固定支払義務を契約Payoutとして表現する場合も、KOの影響を受けない契約であれば対象集合の外に置く。Premiumを一律に特別なトップレベル属性へ移すことは、KO範囲を定義するための必須条件ではない。

### 4.2 不変条件

**`KnockOutProvision`単体で検証する条件**

- `affectedPayoutIds`は空集合でない。
- Barrier条件では`TargetSettlementTreatment`を含まない。
- Target条件では`TargetSettlementTreatment`をちょうど1件含む。

**`EconomicTerms`で検証する条件**

- `payouts`は空でない。各Payoutの`payoutId`は一意である。
- `affectedPayoutIds`に指定したすべてのIDが`payouts`内に存在する。
- `PayAccruedInterest`と`WaiveAccruedInterest`の対象IDは、KO対象集合の**部分集合**である。
- 経過利息Treatmentが参照するのは`InterestRatePayout`に限る。
- 同じPayout IDに矛盾する経過利息Treatmentを重複指定しない。

`affectedPayoutIds`と全Payout IDの**完全一致は要求しない**。

一方、参照先が存在するというだけでは、そのPayoutをKO対象に含めることが契約意図に合っているかまでは証明できない。元の契約条件と対応付ける際に検証すべき問題として残る。

### 4.3 KO対象とEXACT調整対象は異なる

KO対象集合は「どのPayoutの将来分を終了させるか」を表す。

EXACT調整対象は「Target到達回に、どのPayoutのどの取引回・契約条件を変更するか」を表す。

例えば2本のCouponがともにKO対象でも、EXACT時に両方を変更する必要があるとは限らない。**調整対象を`affectedPayoutIds`と無条件に同一視しない。**

現在の仕様では、EXACT専用の別のPayout ID集合や回ごとの`AdjustmentGroup`を契約データに持たせない。対応可能な商品構成について、Payoutの契約形態・Schedule・Fixing規約から調整対象を一意に導けるか検証する。曖昧なケースへの追加情報は未定義である。

## 5. KO成立後の契約上の効果

### 5.1 Termination Date

`terminationDateRule`はKO条件の成立日等を基準に、終了の効力が生じる日を決める。

次の時点は互いに異なる可能性がある。

- **Observation / Trigger Date**：条件を観測・成立判定する日。
- **Termination Date**：早期終了が効力を持つ日。
- **Fixing Date**：Payout算定に必要な市場値を確定する参照日。
- **Payment / Settlement Date**：金銭や資産を支払う・受け渡す日。

例えば3月13日にKO条件が成立し、終了効力日が3月15日で、すでに確定している支払が3月17日に予定されている場合、その支払が必ず消滅するとは限らない。既発生・未決済の義務と、将来新たに発生する義務は分けて扱う。

### 5.2 TargetSettlementTreatment

Target条件には、到達回の取り扱いを表す`TargetSettlementTreatment`がちょうど1件存在する。

| Style | 基本的な意味 | Adjustment Method |
|---|---|---|
| `EXCLUSIVE` | Target到達回の寄与・対象取引を含めずに終了する | なし |
| `INCLUSIVE` | Target到達回を規定どおり扱ってから終了する | なし |
| `EXACT` | Target到達回の経済効果を調整し、最終累積値をTargetに一致させる | 必須 |

`EXACT`では`ExactAdjustmentMethod`として`VARIED_NOTIONAL`または`VARIED_STRIKE`を指定できる。**`style == EXACT`と`adjustmentMethod != null`は同値**という不変条件がある。

- **VARIED_NOTIONAL**：契約で定義された数量・Notionalを変更して到達回を調整する方式。
- **VARIED_STRIKE**：契約で定義されたStrikeまたは交換レートを変更して到達回を調整する方式。

ただし、このEnumだけでは変更対象のPayout、変更パラメータ、調整式まで一意には決まらない。FX Forwardの交換レート変更とDigital Couponの閾値変更は同じ操作ではない。

EXACTで利用可能なPayout構成とMethodの組合せは、契約形態別に定義する必要がある。**サポートが定義されていない組合せを、すべてのPayoutへ機械的に適用してはならない。**

### 5.3 AccruedInterestTreatment

金利Payoutが計算期間の途中で終了する場合、終了日までの経過利息を支払うか放棄するかが問題となる。

- `PayAccruedInterest(payoutIds, paymentDateRule)`：指定した金利Payoutの経過利息を支払う。
- `WaiveAccruedInterest(payoutIds)`：指定した金利Payoutの経過利息を放棄する。
- 支払日の規約として`OriginalPaymentDate`、`RecalculatePaymentDate`、`RelativePaymentDate`がある。

経過利息Treatmentは、すべての金利Payoutに一律に必要なものではない。KOが当該Payoutの**計算期間の途中で効力を持ち得るか**によって、必要性を判定する。日付展開・営業日調整を含む完全な判定は未実装である。

## 6. 契約例

以下の例はデータ構造の表現範囲と、残る設計課題を示すための仮想契約である。市場の一般的なConfirmation条件を網羅するものではない。

### 例A：Barrier KO付き2レッグのクーポンスワップ

| 項目 | 契約条件 |
|---|---|
| Payout A | JPY建てInterestRatePayout、四半期クーポン |
| Payout B | USD建てInterestRatePayout、四半期クーポン |
| Payout C | KOに無関係な別の固定Coupon |
| KO条件 | 四半期の観測日でUSD/JPYが160以上 |
| KO対象 | `{A, B}` |

`payouts = [A, B, C]`でも有効である。KO成立後、A・Bの将来義務は契約規約に従って終了し、Cは存続する。Target条件ではないので`TargetSettlementTreatment`は指定しない。

### 例B：2つのDigital Couponからなるレバレッジ付きクーポンスワップ

JPY支払レッグとUSD受取レッグをそれぞれ`InterestRatePayout`として表現する。以下の金額は、Notional・年率・日数計算を適用した後の説明用の受払額である。

| USD/JPY Fixing `S` | JPY支払レッグ | USD受取レッグ |
|---|---:|---:|
| `S ≤ 150` | 1,500 JPYを支払う | 10 USDを受け取る |
| `S > 150` | 3,000 JPYを支払う | 20 USDを受け取る |

JPY換算した差額は

$$
V(S)=\begin{cases}10(S-150),&S\le150\\20(S-150),&S>150\end{cases}
$$

となる。有利な領域の感応度が2倍で、いわゆるレバレッジ付きの経済効果となる。

| Fixing | JPY支払 | USD受取のJPY換算 | 差額 `V(S)` |
|---|---:|---:|---:|
| 145 | 1,500 | 1,450 | −50 JPY |
| 160 | 3,000 | 3,200 | +200 JPY |

**この交換差額とTargetへの累積寄与は独立である。** 例えばTarget用Strikeを150 JPY/USD、Target用Notionalを10 USDとすると、実額形式のTarget寄与は `max(S−150,0) × 10 USD`。`S=160`のとき寄与は100 JPYであり、実際の交換差額200 JPYとは異なる。

なお、Targetを`max(S−150,0)`のみの**指数差分形式**とする契約も想定されるが、現行の通貨建て`AmountTarget`では、その単位を忠実に表す方法は未定義である。

**EXACTの論点。** Targetが250 JPY、直前の累積が180 JPY、第5回Fixingが160なら、当該回の通常寄与は100 JPYでTarget残額は70 JPYとなる。EXACTでは当該回の寄与を70 JPYに制限する規約が必要になる。しかし、この事実だけではJPYレッグ・USDレッグのどちらを、どのNotionalやRateで調整するかは決まらない。仮に両レッグのNotionalを同率0.7倍にする方法を採るとしても、**Payout数量の調整に連動してTarget寄与をどう扱うか**を契約規約として定めなければならない。これは市場標準として確定した調整方式を示すものではない。

**表現上の注意。** 現行の`ThresholdRateSpecification`は`upperExclusive`で境界を表すため、`S < 150`と`S ≥ 150`は区別できるが、この例の`S ≤ 150`と`S > 150`の等号をそのまま再現するには境界規約の拡張が必要である。

### 例C：単一SettlementPayoutによる反復FX Forward型TARF

1つの`SettlementPayout`で、当初予定の12回のFX決済を表す。契約レートと決済数量は、予定決済回番号を評価軸とする`OrdinalBasedSchedule`で表現する。

| 条件 | 値 |
|---|---|
| 契約レート | 150 JPY/USD |
| 各回のFX決済数量 | 100 USD（説明用） |
| Target用Strike | 150 JPY/USD |
| Target用Notional | 10 USD |
| Target寄与 | `max(S−150,0) × 10 USD` |
| KO対象 | `{FX_Forward}` |

`S=160`のとき、FX決済の市場差額は1,000 JPYだが、Target寄与は100 JPYである。これらが異なることはモデル上の矛盾ではない。

`EXACT / VARIED_NOTIONAL`を解決するには、到達回の交換数量とTarget寄与の関係を契約条件で定める必要がある。**TargetのNotionalとFX決済数量が同一であることは要求しない。** Target観測回とFX予定決済回をどう対応付けるかも、Fixing・決済Scheduleの解決が必要である。

### 例D：Option Strip型TARF

契約が、各Fixing回について独立したCall/Putの取引を定める場合、概念的には次のようなPayout構成となる。

```text
Call-1, Put-1,
Call-2, Put-2,
...
Call-12, Put-12
```

KO対象には、該当するOptionのID群を指定する。第5回でTargetに到達した場合、第5回のOption群がEXACT調整の候補、後続回のOption群が終了の候補となる。ただし、**OptionPayoutは現行モデルでは未実装**であり、複数OptionとTarget観測回の対応規約も未定義である。

また、クーポンスワップやSettlementPayoutを価格評価のためにCall/Putへ分解しただけの場合は、契約上のPayoutをOption Stripへ変更しない。

### 例E：KO対象外Premium・独立Payoutの共存

```text
EconomicTerms.payouts =
  [JPY_Digital, USD_Digital, Independent_Coupon, Premium]

KnockOutProvision.affectedPayoutIds =
  {JPY_Digital, USD_Digital}
```

この構成では`Independent_Coupon`および`Premium`はKOの影響を受けない。Premiumを表す専用Payout型は現行実装にないため、これは契約上の共存関係を説明する例である。

仮に`Independent_Coupon`も対象ID集合へ入れてしまった場合、ID参照の存在検証だけでは契約意図と一致しているか判別できない。この問題は、契約ソースからの変換・承認時のチェックなどで扱う必要がある。

## 7. 不変条件と失敗条件の検証例

| 条件 | 期待結果 | 検証場所・状況 |
|---|---|---|
| KO対象IDが空集合 | 拒否 | `KnockOutProvision`・仕様上の追加検証 |
| KO対象に未知IDを含む | 拒否 | `EconomicTerms`・仕様上の追加検証 |
| Payout A・BがKO対象、Cは対象外 | 許可 | `EconomicTerms`・仕様上の追加検証 |
| 経過利息TreatmentがKO対象外Cを参照 | 拒否 | `EconomicTerms`・仕様上の追加検証 |
| 経過利息Treatmentが`SettlementPayout`を参照 | 拒否 | `EconomicTerms`・現行の型適合性検証 |
| 同じPayoutに経過利息Treatmentを二重指定 | 拒否 | `EconomicTerms`・現行検証 |
| Barrier条件なのにTargetSettlementTreatmentを含む | 拒否 | `KnockOutProvision`・現行検証 |
| Target条件なのにTargetSettlementTreatmentが0件／2件 | 拒否 | `KnockOutProvision`・現行検証 |
| EXACTなのにAdjustment Methodがない | 拒否 | `TargetSettlementTreatment`・現行検証 |
| INCLUSIVEにAdjustment Methodが付いている | 拒否 | `TargetSettlementTreatment`・現行検証 |
| EXACTを未対応のPayout構成に適用 | 拒否すべき | 商品構成検証・未実装 |
| 日付だけ一致する無関係なPayout | それだけで調整対象にしない | Schedule・契約関連の解決・未実装 |

これらの検証は性質の異なる失敗を捉える。例えば「正の値を持つDateBasedScheduleを拒否する」テストと「OrdinalBasedSchedule内の負の値を拒否する」テストは、Scheduleの種類と値の制約をそれぞれ検証する別のテストである。

## 8. 未確定の仕様と制約

### 8.1 EXACT調整

- **許容するPayout構成**：単一`SettlementPayout`、二通貨のDigital Coupon 2レッグ、契約上のOption Stripなどについて、どの組合せが各Adjustment Methodに対応するか。
- **実際に変更するパラメータ**：EXACT対象回の何を変えるか。二通貨Couponでは両レッグのNotionalを変えるとは限らない。
- **調整の計算式**：レバレッジ、EKI、Target累積倍率、実額／指数差分形式、通貨換算を含む契約条件と整合する式。
- **対象回の解決**：Target観測回と各Payoutの計算期間、Fixing、決済回の対応。一致する回番号や日付だけで関係を推定しない。
- **CountTargetへのEXACT適用**：部分到達の意味が定義されていない。
- **追加の参照情報**：既存の契約構造から調整対象が一意に決まらない場合、どの情報が必要か。

### 8.2 KOの実現処理

- 期中KOの可能性がある金利Payoutに、経過利息Treatmentを必須とする完全な判定。
- KO前に確定したが未決済の支払・受渡義務の扱い。
- 調整済み日付の生成、Schedule展開、当初予定回番号の維持。
- KO成立状態や累積状態の管理、実現Cashflowの生成。

### 8.3 モデルの表現範囲

- FX差額の指数差分／ポイント累積型Targetの単位・型。
- Digital Couponの閾値で等号をどちらに含めるか。
- 独立Option StripおよびPremium専用Payoutの具体型。
- 現在のモデルで表せる契約条件と、後続の評価・解決エンジンが計算できる範囲の区別。

## 9. 参考情報

### 実装コード

- [EconomicTerms](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/product/EconomicTerms.kt)
- [KnockOutProvision / KnockOutCondition](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/product/termination/KnockOutProvision.kt)
- [TerminationEffect](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/product/termination/TerminationEffect.kt)
- [TargetAccumulationRule](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/main/kotlin/com/example/economic/product/termination/TargetAccumulationRule.kt)
- [TARF構築例（テスト）](https://github.com/Kota-Isayama/rfq-kotlin/blob/main/economic-model/src/test/kotlin/com/example/economic/TarfBuildTest.kt)

### 参考となる外部モデル・契約仕様

- [FINOS CDM — Product Model](https://cdm.finos.org/docs/product-model/)
- [FpML — FX Targetsスキーマ](https://www.fpml.org/spec/fpml-5-12-4-rec-1/html/recordkeeping/schemaDocumentation/schemas/fpml-fx-targets-5-12_xsd/schema-overview.html)
- [FpML — FX Target Confirmation例一覧](https://www.fpml.org/spec/fpml-5-12-4-rec-1/html/confirmation/fpml-5-12-examples.html)

これらの外部仕様は、用語・契約表現・市場規約を検証するための参考資料であり、外部仕様のすべての合法状態がこのKotlinモデルで表現または評価できることを意味しない。
