package com.finflow.core.wealth.enums;

public enum LiabilityType {
    MORTGAGE("Vay mua nhà / BĐS"),
    CONSUMER_LOAN("Vay tiêu dùng / Trả góp"),
    CREDIT_CARD("Dư nợ thẻ tín dụng"),
    PERSONAL_DEBT("Vay người thân / Bạn bè"),
    OTHER("Khoản nợ khác");

    private final String displayName;

    LiabilityType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
