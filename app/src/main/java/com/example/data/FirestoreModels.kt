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

@Keep
@IgnoreExtraProperties
data class CropCycle(
    @DocumentId val id: String = "",
    val crop: String = "",
    val district: String = "",
    val season: String = "KHARIF",
    val sowingDate: String = "",
    val areaHectares: Double = 0.0,
    val expectedYieldQuintals: Double = 0.0,
    val status: String = "active",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FarmExpense(
    @DocumentId val id: String = "",
    val crop: String = "",
    val category: String = "SEEDS",
    val amount: Double = 0.0,
    val expenseDate: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BuyerRequirement(
    @DocumentId val id: String = "",
    val companyName: String = "",
    val crop: String = "",
    val district: String = "",
    val requiredQtyQuintals: Double = 0.0,
    val offeredPricePerQuintal: Double = 0.0,
    val contactRef: String = "",
    val verificationStatus: String = "PENDING_ADMIN",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "main",
    val displayName: String = "",
    val role: String = "farmer", // "farmer" or "buyer" (admin only via Firebase Auth custom claim)
    val district: String = "Guntur",
    val contactRef: String = "",
    val verificationStatus: String = "unverified", // "unverified", "verified", "rejected" (admin-managed)
    val preferredLanguage: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProduceEnquiry(
    @DocumentId val id: String = "",
    val listingCrop: String = "",
    val district: String = "",
    val counterpartyName: String = "",
    val quantityQuintals: Double = 0.0,
    val offeredPricePerQuintal: Double = 0.0,
    val status: String = "pending", // "pending", "accepted", "rejected", "completed"
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

