package com.example.economic.base.party

data class BuyerSeller(
    val buyer: CounterpartyRole,
    val seller: CounterpartyRole,
) {
    init {
        require(buyer != seller) {
            "Buyer and seller must be different."
        }
    }
}
