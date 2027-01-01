package com.example.domain

/**
 * Authoritative state machine enforcing legal transitions, actor roles, and cancellation rules.
 */
object DeliveryStateMachine {
    private val allowedTransitions: Map<DeliveryStatus, Set<DeliveryStatus>> = mapOf(
        DeliveryStatus.REQUEST_CREATED to setOf(
            DeliveryStatus.SEARCHING_FOR_DRIVER,
            DeliveryStatus.CANCELLED
        ),
        DeliveryStatus.SEARCHING_FOR_DRIVER to setOf(
            DeliveryStatus.DRIVER_ASSIGNED,
            DeliveryStatus.CANCELLED
        ),
        DeliveryStatus.DRIVER_ASSIGNED to setOf(
            DeliveryStatus.DRIVER_TRAVELLING_TO_PICKUP,
            DeliveryStatus.CANCELLED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.DRIVER_TRAVELLING_TO_PICKUP to setOf(
            DeliveryStatus.DRIVER_ARRIVED_AT_PICKUP,
            DeliveryStatus.CANCELLED,
            DeliveryStatus.COLLECTION_FAILED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.DRIVER_ARRIVED_AT_PICKUP to setOf(
            DeliveryStatus.COLLECTION_VERIFICATION_PENDING,
            DeliveryStatus.COLLECTION_FAILED,
            DeliveryStatus.CANCELLED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.COLLECTION_VERIFICATION_PENDING to setOf(
            DeliveryStatus.PARCEL_COLLECTED,
            DeliveryStatus.COLLECTION_FAILED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.PARCEL_COLLECTED to setOf(
            DeliveryStatus.DELIVERY_IN_PROGRESS,
            DeliveryStatus.DELIVERY_FAILED,
            DeliveryStatus.RETURN_REQUIRED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.DELIVERY_IN_PROGRESS to setOf(
            DeliveryStatus.DRIVER_ARRIVED_AT_DESTINATION,
            DeliveryStatus.DELIVERY_FAILED,
            DeliveryStatus.RETURN_REQUIRED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.DRIVER_ARRIVED_AT_DESTINATION to setOf(
            DeliveryStatus.DELIVERY_CONFIRMATION_PENDING,
            DeliveryStatus.DELIVERY_FAILED,
            DeliveryStatus.RETURN_REQUIRED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.DELIVERY_CONFIRMATION_PENDING to setOf(
            DeliveryStatus.DELIVERED,
            DeliveryStatus.COMPLETED,
            DeliveryStatus.DELIVERY_FAILED,
            DeliveryStatus.RETURN_REQUIRED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.DELIVERED to setOf(
            DeliveryStatus.COMPLETED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.COLLECTION_FAILED to setOf(
            DeliveryStatus.CANCELLED,
            DeliveryStatus.DISPUTED,
            DeliveryStatus.SEARCHING_FOR_DRIVER
        ),
        DeliveryStatus.DELIVERY_FAILED to setOf(
            DeliveryStatus.RETURN_REQUIRED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.RETURN_REQUIRED to setOf(
            DeliveryStatus.RETURN_IN_PROGRESS,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.RETURN_IN_PROGRESS to setOf(
            DeliveryStatus.RETURNED,
            DeliveryStatus.DISPUTED
        ),
        DeliveryStatus.DISPUTED to setOf(
            DeliveryStatus.RETURN_REQUIRED,
            DeliveryStatus.COMPLETED,
            DeliveryStatus.CANCELLED,
            DeliveryStatus.RETURNED
        )
    )

    private val postCollectionStatuses = setOf(
        DeliveryStatus.PARCEL_COLLECTED,
        DeliveryStatus.DELIVERY_IN_PROGRESS,
        DeliveryStatus.DRIVER_ARRIVED_AT_DESTINATION,
        DeliveryStatus.DELIVERY_CONFIRMATION_PENDING,
        DeliveryStatus.DELIVERED,
        DeliveryStatus.RETURN_REQUIRED,
        DeliveryStatus.RETURN_IN_PROGRESS
    )

    fun canTransition(from: DeliveryStatus, to: DeliveryStatus): Boolean {
        return allowedTransitions[from]?.contains(to) == true
    }

    fun isPostCollection(status: DeliveryStatus): Boolean = status in postCollectionStatuses

    fun validateCancellation(current: DeliveryStatus, isAdmin: Boolean): Result<String> {
        if (current.isTerminal) {
            return Result.failure(IllegalStateException("Delivery is already ${current.label}."))
        }
        if (isPostCollection(current) && !isAdmin) {
            return Result.failure(
                IllegalStateException(
                    "Parcel has already been collected. Standard cancellation is blocked — submit a return or dispute request instead."
                )
            )
        }
        return Result.success(
            when (current) {
                DeliveryStatus.REQUEST_CREATED, DeliveryStatus.SEARCHING_FOR_DRIVER ->
                    "Cancelled prior to driver assignment."
                else -> "Cancelled after assignment prior to collection (review compensation policy if applicable)."
            }
        )
    }

    fun nextDriverAction(status: DeliveryStatus): Pair<DeliveryStatus, String>? = when (status) {
        DeliveryStatus.DRIVER_ASSIGNED -> DeliveryStatus.DRIVER_TRAVELLING_TO_PICKUP to "Start Trip to Pickup"
        DeliveryStatus.DRIVER_TRAVELLING_TO_PICKUP -> DeliveryStatus.DRIVER_ARRIVED_AT_PICKUP to "Mark Arrived at Pickup"
        DeliveryStatus.DRIVER_ARRIVED_AT_PICKUP -> DeliveryStatus.COLLECTION_VERIFICATION_PENDING to "Request Shop Verification"
        DeliveryStatus.PARCEL_COLLECTED -> DeliveryStatus.DELIVERY_IN_PROGRESS to "Start Delivery to Recipient"
        DeliveryStatus.DELIVERY_IN_PROGRESS -> DeliveryStatus.DRIVER_ARRIVED_AT_DESTINATION to "Mark Arrived at Destination"
        DeliveryStatus.DRIVER_ARRIVED_AT_DESTINATION -> DeliveryStatus.DELIVERY_CONFIRMATION_PENDING to "Confirm Cash & Recipient OTP"
        else -> null
    }
}
