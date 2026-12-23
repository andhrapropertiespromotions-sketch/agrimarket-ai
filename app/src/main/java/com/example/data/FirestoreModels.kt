package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class MarketObservation(
    @DocumentId val id: String = "",
    val crop: String = "",
    val district: String = "",
    val market: String = "",
    val observationDate: String = "",
    val minPrice: Double = 0.0,
    val maxPrice: Double = 0.0,
    val modalPrice: Double = 0.0,
    val arrivalsTonnes: Double = 0.0,
    val sourceType: String = "MANUAL_USER",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProduceListing(
    @DocumentId val id: String = "",
    val crop: String = "",
    val district: String = "",
    val quantityQuintals: Double = 0.0,
    val expectedPrice: Double = 0.0,
    val grade: String = "A",
    val status: String = "open",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SoilReport(
    @DocumentId val id: String = "",
    val crop: String = "",
    val testDate: String = "",
    val nitrogen: Double = 0.0,
    val phosphorus: Double = 0.0,
    val potassium: Double = 0.0,
    val ph: Double = 7.0,
    val ec: Double = 0.5,
    val moisturePct: Double = 50.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InsuranceDraft(
    @DocumentId val id: String = "",
    val crop: String = "",
    val district: String = "",
    val season: String = "KHARIF",
    val areaHectares: Double = 0.0,
    val sumInsured: Double = 0.0,
    val estimatedPremium: Double = 0.0,
    val status: String = "PREPARED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PriceAlert(
    @DocumentId val id: String = "",
    val crop: String = "",
    val district: String = "",
    val condition: String = "ABOVE",
    val thresholdPrice: Double = 0.0,
    val active: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
