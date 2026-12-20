package com.finflow.core.wealth.enums;

public enum AssetType {
    CASH("Tiền mặt", LiquidityLevel.HIGH, AssetAllocationGroup.DEFENSIVE),
    SAVINGS("Tiết kiệm ngân hàng", LiquidityLevel.MEDIUM, AssetAllocationGroup.DEFENSIVE),
    GOLD("Vàng", LiquidityLevel.MEDIUM, AssetAllocationGroup.INCOME_HEDGE),
    BOND("Trái phiếu", LiquidityLevel.LOW, AssetAllocationGroup.INCOME_HEDGE),
    STOCK("Cổ phiếu", LiquidityLevel.MEDIUM, AssetAllocationGroup.GROWTH),
    MUTUAL_FUND("Chứng chỉ quỹ", LiquidityLevel.MEDIUM, AssetAllocationGroup.GROWTH),
    REAL_ESTATE("Bất động sản", LiquidityLevel.LOW, AssetAllocationGroup.ALTERNATIVE),
    CRYPTO("Tiền mã hóa", LiquidityLevel.MEDIUM, AssetAllocationGroup.ALTERNATIVE),
    OTHER("Khác", LiquidityLevel.LOW, AssetAllocationGroup.ALTERNATIVE);

    private final String displayName;
    private final LiquidityLevel defaultLiquidity;
    private final AssetAllocationGroup allocationGroup;

    AssetType(String displayName, LiquidityLevel defaultLiquidity, AssetAllocationGroup allocationGroup) {
        this.displayName = displayName;
        this.defaultLiquidity = defaultLiquidity;
        this.allocationGroup = allocationGroup;
    }

    public String getDisplayName() {
        return displayName;
    }

    public LiquidityLevel getDefaultLiquidity() {
        return defaultLiquidity;
    }

    public AssetAllocationGroup getAllocationGroup() {
        return allocationGroup;
    }
}
