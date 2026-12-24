package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your AgriMarket cloud workspace.")

    private inline fun <reified T> observeSubcollection(
        subcollection: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subcollection"
        emitAll(
            db.collection("users").document(uid).collection(subcollection)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val ex = fsError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMarketObservations(): Flow<List<MarketObservation>> =
        observeSubcollection("marketObservations")

    fun observeListings(): Flow<List<ProduceListing>> =
        observeSubcollection("listings")

    fun observeSoilReports(): Flow<List<SoilReport>> =
        observeSubcollection("soilReports")

    fun observeInsuranceDrafts(): Flow<List<InsuranceDraft>> =
        observeSubcollection("insuranceDrafts")

    fun observeAlerts(): Flow<List<PriceAlert>> =
        observeSubcollection("alerts")

    fun observeCropCycles(): Flow<List<CropCycle>> =
        observeSubcollection("cropCycles")

    fun observeFarmExpenses(): Flow<List<FarmExpense>> =
        observeSubcollection("farmExpenses")

    fun observeBuyerRequirements(): Flow<List<BuyerRequirement>> =
        observeSubcollection("buyerRequirements")

    suspend fun addMarketObservation(obs: MarketObservation): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/marketObservations"
        return try {
            val uid = requireUserId()
            require(obs.crop.length in 2..60) { "Crop name must be 2–60 characters" }
            require(obs.district.length in 2..60) { "District must be 2–60 characters" }
            require(obs.market.length in 2..80) { "Market name must be 2–80 characters" }
            require(obs.minPrice >= 0.0 && obs.maxPrice >= obs.minPrice) { "Max price must be >= min price" }
            require(obs.modalPrice > 0.0) { "Modal price must be greater than zero" }
            require(obs.arrivalsTonnes >= 0.0) { "Arrivals cannot be negative" }

            val docRef = db.collection("users").document(uid).collection("marketObservations").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("crop", obs.crop.trim())
                put("district", obs.district.trim())
                put("market", obs.market.trim())
                put("observationDate", obs.observationDate.trim())
                put("minPrice", obs.minPrice)
                put("maxPrice", obs.maxPrice)
                put("modalPrice", obs.modalPrice)
                put("arrivalsTonnes", obs.arrivalsTonnes)
                put("sourceType", obs.sourceType)
                if (obs.notes.isNotBlank()) put("notes", obs.notes.trim().take(500))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addListing(listing: ProduceListing): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/listings"
        return try {
            val uid = requireUserId()
            require(listing.quantityQuintals > 0.0) { "Quantity must be positive" }
            require(listing.expectedPrice > 0.0) { "Expected price must be positive" }
            val docRef = db.collection("users").document(uid).collection("listings").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("crop", listing.crop.trim())
                put("district", listing.district.trim())
                put("quantityQuintals", listing.quantityQuintals)
                put("expectedPrice", listing.expectedPrice)
                put("grade", listing.grade)
                put("status", "open")
                if (listing.notes.isNotBlank()) put("notes", listing.notes.trim().take(500))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateListingStatus(listingId: String, newStatus: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/listings/$listingId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("listings").document(listingId)
            path = docRef.path
            docRef.update(
                mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSoilReport(report: SoilReport): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/soilReports"
        return try {
            val uid = requireUserId()
            require(report.ph in 0.0..14.0) { "Soil pH must be between 0 and 14" }
            require(report.moisturePct in 0.0..100.0) { "Moisture must be 0–100%" }
            val docRef = db.collection("users").document(uid).collection("soilReports").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("crop", report.crop.trim())
                put("testDate", report.testDate.trim())
                put("nitrogen", report.nitrogen)
                put("phosphorus", report.phosphorus)
                put("potassium", report.potassium)
                put("ph", report.ph)
                put("ec", report.ec)
                put("moisturePct", report.moisturePct)
                if (report.notes.isNotBlank()) put("notes", report.notes.trim().take(500))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addInsuranceDraft(draft: InsuranceDraft): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/insuranceDrafts"
        return try {
            val uid = requireUserId()
            require(draft.areaHectares > 0.0) { "Area must be greater than zero" }
            val docRef = db.collection("users").document(uid).collection("insuranceDrafts").document()
            path = docRef.path
            val payload = mapOf(
                "crop" to draft.crop.trim(),
                "district" to draft.district.trim(),
                "season" to draft.season,
                "areaHectares" to draft.areaHectares,
                "sumInsured" to draft.sumInsured,
                "estimatedPremium" to draft.estimatedPremium,
                "status" to draft.status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addPriceAlert(alert: PriceAlert): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/alerts"
        return try {
            val uid = requireUserId()
            require(alert.thresholdPrice > 0.0) { "Threshold price must be greater than zero" }
            val docRef = db.collection("users").document(uid).collection("alerts").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("crop", alert.crop.trim())
                put("district", alert.district.trim())
                put("condition", alert.condition)
                put("thresholdPrice", alert.thresholdPrice)
                put("active", alert.active)
                if (alert.notes.isNotBlank()) put("notes", alert.notes.trim().take(300))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePriceAlert(alertId: String, active: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("alerts").document(alertId)
            path = docRef.path
            docRef.update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCropCycle(cycle: CropCycle): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/cropCycles"
        return try {
            val uid = requireUserId()
            require(cycle.areaHectares > 0.0) { "Area must be positive" }
            require(cycle.expectedYieldQuintals > 0.0) { "Expected yield must be positive" }
            val docRef = db.collection("users").document(uid).collection("cropCycles").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("crop", cycle.crop.trim())
                put("district", cycle.district.trim())
                put("season", cycle.season)
                put("sowingDate", cycle.sowingDate.trim())
                put("areaHectares", cycle.areaHectares)
                put("expectedYieldQuintals", cycle.expectedYieldQuintals)
                put("status", "active")
                if (cycle.notes.isNotBlank()) put("notes", cycle.notes.trim().take(400))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCropCycleStatus(cycleId: String, newStatus: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/cropCycles/$cycleId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("cropCycles").document(cycleId)
            path = docRef.path
            docRef.update(
                mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addFarmExpense(expense: FarmExpense): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/farmExpenses"
        return try {
            val uid = requireUserId()
            require(expense.amount > 0.0) { "Amount must be positive" }
            val docRef = db.collection("users").document(uid).collection("farmExpenses").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("crop", expense.crop.trim())
                put("category", expense.category)
                put("amount", expense.amount)
                put("expenseDate", expense.expenseDate.trim())
                if (expense.notes.isNotBlank()) put("notes", expense.notes.trim().take(300))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addBuyerRequirement(req: BuyerRequirement): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/buyerRequirements"
        return try {
            val uid = requireUserId()
            require(req.companyName.trim().length in 2..100) { "Company name must be 2–100 chars" }
            require(req.requiredQtyQuintals > 0.0) { "Quantity must be positive" }
            require(req.offeredPricePerQuintal > 0.0) { "Offered price must be positive" }
            require(req.contactRef.trim().length >= 3) { "Contact / licence reference required" }
            val docRef = db.collection("users").document(uid).collection("buyerRequirements").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("companyName", req.companyName.trim())
                put("crop", req.crop.trim())
                put("district", req.district.trim())
                put("requiredQtyQuintals", req.requiredQtyQuintals)
                put("offeredPricePerQuintal", req.offeredPricePerQuintal)
                put("contactRef", req.contactRef.trim().take(120))
                put("verificationStatus", req.verificationStatus)
                if (req.notes.isNotBlank()) put("notes", req.notes.trim().take(400))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfiles(): Flow<List<UserProfile>> =
        observeSubcollection("profile")

    fun observeEnquiries(): Flow<List<ProduceEnquiry>> =
        observeSubcollection("enquiries")

    suspend fun checkAdminClaim(): Boolean = try {
        val user = auth.currentUser ?: return false
        val token = user.getIdToken(false).await()
        token.claims["admin"] == true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/profile/main"
        return try {
            val uid = requireUserId()
            require(profile.displayName.trim().length in 2..80) { "Display name must be 2–80 characters" }
            require(profile.role in listOf("farmer", "buyer")) { "Role must be farmer or buyer" }
            val docRef = db.collection("users").document(uid).collection("profile").document("main")
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = buildMap<String, Any> {
                    put("displayName", profile.displayName.trim())
                    put("role", profile.role)
                    put("district", profile.district.trim().ifBlank { "Guntur" })
                    put("preferredLanguage", if (profile.preferredLanguage == "te") "te" else "en")
                    if (profile.contactRef.isNotBlank()) put("contactRef", profile.contactRef.trim().take(120))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("displayName", profile.displayName.trim())
                    put("role", profile.role)
                    put("district", profile.district.trim().ifBlank { "Guntur" })
                    put("verificationStatus", "unverified")
                    put("preferredLanguage", if (profile.preferredLanguage == "te") "te" else "en")
                    if (profile.contactRef.isNotBlank()) put("contactRef", profile.contactRef.trim().take(120))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addEnquiry(enquiry: ProduceEnquiry): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/enquiries"
        return try {
            val uid = requireUserId()
            require(enquiry.listingCrop.trim().length in 2..60) { "Crop name required" }
            require(enquiry.counterpartyName.trim().length in 2..100) { "Counterparty name required" }
            require(enquiry.quantityQuintals > 0.0) { "Quantity must be positive" }
            require(enquiry.offeredPricePerQuintal > 0.0) { "Offered price must be positive" }
            val docRef = db.collection("users").document(uid).collection("enquiries").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("listingCrop", enquiry.listingCrop.trim())
                put("district", enquiry.district.trim().ifBlank { "Guntur" })
                put("counterpartyName", enquiry.counterpartyName.trim())
                put("quantityQuintals", enquiry.quantityQuintals)
                put("offeredPricePerQuintal", enquiry.offeredPricePerQuintal)
                put("status", "pending")
                if (enquiry.notes.isNotBlank()) put("notes", enquiry.notes.trim().take(400))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEnquiryStatus(enquiryId: String, newStatus: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/enquiries/$enquiryId"
        return try {
            val uid = requireUserId()
            require(newStatus in listOf("pending", "accepted", "rejected", "completed")) { "Invalid status" }
            val docRef = db.collection("users").document(uid).collection("enquiries").document(enquiryId)
            path = docRef.path
            docRef.update(
                mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(subcollection: String, docId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/$subcollection/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection(subcollection).document(docId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
