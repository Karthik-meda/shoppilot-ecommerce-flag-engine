export const UserRole = Object.freeze({
    CUSTOMER: "CUSTOMER",
    ADMIN: "ADMIN"
});

export const OrderStatus = Object.freeze({
    PLACED: "PLACED",
    CONFIRMED: "CONFIRMED",
    CANCELLED: "CANCELLED"
});

export const RuleType = Object.freeze({
    MEMBERSHIP: "MEMBERSHIP",
    MIN_ORDER_AMOUNT: "MIN_ORDER_AMOUNT",
    LOCATION: "LOCATION",
    PERCENTAGE: "PERCENTAGE"
});

export const RuleOperator = Object.freeze({
    EQUALS: "EQUALS",
    IN: "IN",
    GTE: "GTE",
    GT: "GT",
    ROLLOUT: "ROLLOUT"
});

export const LogicalOperator = Object.freeze({
    AND: "AND",
    OR: "OR"
});
