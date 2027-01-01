package com.example.domain

enum class AppMode(val label: String) {
    CUSTOMER("Customer"),
    DRIVER("Driver"),
    VERIFY("Verify"),
    ADMIN("Admin")
}

enum class DriverApplicationStatus(val label: String) {
    DRAFT("Draft"),
    SUBMITTED("Submitted"),
    UNDER_REVIEW("Under Review"),
    MORE_INFORMATION_REQUIRED("More Info Required"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    SUSPENDED("Suspended"),
    EXPIRED("Expired")
}

enum class DriverFinancialStatus(val label: String) {
    CLEAR("Clear"),
    PAYMENT_REQUIRED("Payment Required"),
    AWAITING_VERIFICATION("Awaiting Verification")
}

enum class DocumentType(val label: String, val required: Boolean, val requiresExpiry: Boolean) {
    NATIONAL_ID_FRONT("National ID (Front)", true, false),
    NATIONAL_ID_BACK("National ID (Back)", true, false),
    DRIVERS_LICENCE("Driver's Licence", true, true),
    SELFIE("Recent Face Photo / Selfie", true, false),
    VEHICLE_PHOTO("Vehicle Photograph", true, false),
    VEHICLE_REGISTRATION("Vehicle Registration Book", true, false),
    INSURANCE("Motor Insurance Certificate", true, true)
}

enum class DocumentReviewStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    EXPIRED("Expired")
}

enum class VehicleType(val label: String, val maxPackages: Int) {
    MOTORBIKE("Motorbike", 4),
    HATCHBACK("Hatchback / Sedan", 12),
    PICKUP("Bakkie / Pickup", 25),
    VAN("Delivery Van", 50)
}

enum class DeliveryCategory(val label: String) {
    FOOD("Food"),
    GROCERIES("Groceries"),
    CLOTHING("Clothing"),
    DOCUMENTS("Documents"),
    PARCELS("Parcels"),
    ELECTRONICS("Electronics"),
    SHOPPING("Shopping"),
    OTHER("Other Legal")
}

enum class CollectionMode(val label: String, val description: String, val enabledInV1: Boolean) {
    READY_COLLECTION(
        "Ready Collection",
        "Item already paid for or ready for immediate pickup.",
        true
    ),
    CUSTOMER_ARRANGED_COLLECTION(
        "Customer-Arranged",
        "You arranged payment & release directly with the shop.",
        true
    ),
    AUTHORISED_SHOPPING_ASSISTANCE(
        "Shopping Assistance",
        "Requires separate purchase authorisation (disabled in V1).",
        false
    )
}

enum class DeliveryStatus(val label: String, val stepIndex: Int, val isTerminal: Boolean = false) {
    REQUEST_CREATED("Request Created", 0),
    SEARCHING_FOR_DRIVER("Searching for Driver", 1),
    DRIVER_ASSIGNED("Driver Assigned", 2),
    DRIVER_TRAVELLING_TO_PICKUP("En Route to Pickup", 3),
    DRIVER_ARRIVED_AT_PICKUP("Arrived at Pickup", 4),
    COLLECTION_VERIFICATION_PENDING("Verification Pending", 5),
    PARCEL_COLLECTED("Parcel Collected", 6),
    DELIVERY_IN_PROGRESS("Delivery in Progress", 7),
    DRIVER_ARRIVED_AT_DESTINATION("Arrived at Destination", 8),
    DELIVERY_CONFIRMATION_PENDING("OTP Confirmation Pending", 9),
    DELIVERED("Delivered", 10),
    COMPLETED("Completed", 11, isTerminal = true),
    CANCELLED("Cancelled", -1, isTerminal = true),
    COLLECTION_FAILED("Collection Failed", -1),
    DELIVERY_FAILED("Delivery Failed", -1),
    RETURN_REQUIRED("Return Required", -1),
    RETURN_IN_PROGRESS("Return in Progress", -1),
    RETURNED("Returned", -1, isTerminal = true),
    DISPUTED("Disputed", -1)
}

enum class LedgerEntryType(val label: String) {
    COMMISSION_DUE("Commission Due"),
    SETTLEMENT_VERIFIED("Verified EcoCash Settlement"),
    ADMIN_ADJUSTMENT("Admin Adjustment")
}

enum class SettlementStatus(val label: String) {
    SUBMITTED("Submitted"),
    AWAITING_VERIFICATION("Awaiting Verification"),
    VERIFIED("Verified"),
    REJECTED("Rejected"),
    REVERSED("Reversed")
}

enum class AdminRole(val label: String) {
    SUPER_ADMIN("Super Admin"),
    DRIVER_VERIFICATION_ADMIN("Verification Admin"),
    FINANCE_ADMIN("Finance Admin"),
    OPERATIONS_ADMIN("Operations Admin"),
    SUPPORT_ADMIN("Support Admin")
}

enum class DisputeCategory(val label: String) {
    SHOP_REFUSED_RELEASE("Shop Refused Release"),
    ITEM_UNAVAILABLE("Item Unavailable"),
    INCORRECT_ADDRESS("Incorrect Pickup Info"),
    RECIPIENT_UNAVAILABLE("Recipient Unavailable"),
    CASH_REFUSAL("Cash Payment Refused / Disagreed"),
    PARCEL_DAMAGED("Parcel Damaged"),
    PARCEL_LOST("Parcel Lost"),
    WRONG_ITEM("Wrong Item Collected"),
    BREAKDOWN_ACCIDENT("Driver Breakdown / Accident"),
    PROHIBITED_ITEM("Suspected Prohibited Item"),
    MISCONDUCT("Misconduct Report"),
    IDENTITY_APPEAL("Identity / Restriction Appeal")
}

enum class DisputeStatus(val label: String) {
    OPEN("Open"),
    UNDER_REVIEW("Under Review"),
    RESOLVED("Resolved")
}

enum class IdentityFlagStatus(val label: String) {
    OPEN("Open Review"),
    APPEAL_SUBMITTED("Appeal Submitted"),
    RESTRICTED("Restricted"),
    CLEARED("Cleared")
}

inline fun <reified T : Enum<T>> enumValueOrDefault(name: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
