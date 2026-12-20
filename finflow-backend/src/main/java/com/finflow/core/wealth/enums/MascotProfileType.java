package com.finflow.core.wealth.enums;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

public enum MascotProfileType {
    TURTLE_CONSERVATIVE(
            "Rùa Kiên Nhẫn",
            "Bảo thủ tuyệt đối",
            "Ưu tiên an toàn vốn và thanh khoản cao nhất, hạn chế tối đa biến động ngắn hạn.",
            75, 20, 5, 0
    ),
    BEAVER_CAUTIOUS(
            "Hải Ly Tích Lũy",
            "Thận trọng",
            "Tích lũy đều đặn từng tháng, hướng đến mục tiêu vượt lạm phát nhẹ nhàng và bền vững.",
            50, 30, 20, 0
    ),
    OWL_BALANCED(
            "Cú Thông Thái",
            "Cân bằng",
            "Hài hòa giữa lớp phòng thủ vững chắc và các tài sản tăng trưởng ổn định trung - dài hạn.",
            30, 25, 35, 10
    ),
    FOX_GROWTH(
            "Cáo Linh Hoạt",
            "Tăng trưởng",
            "Sẵn sàng chấp nhận rung lắc trung hạn để tối ưu hóa tốc độ tăng trưởng tài sản dài hạn.",
            15, 15, 55, 15
    ),
    EAGLE_AGGRESSIVE(
            "Đại Bàng Săn Sóng",
            "Mạo hiểm cao",
            "Tối đa hóa lợi nhuận dài hạn, đủ bản lĩnh chịu đựng các nhịp sụt giảm sâu ngắn hạn.",
            10, 10, 60, 20
    );

    private final String mascotName;
    private final String profileLabel;
    private final String description;
    private final int defensivePct;
    private final int incomeHedgePct;
    private final int growthPct;
    private final int alternativePct;

    MascotProfileType(
            String mascotName,
            String profileLabel,
            String description,
            int defensivePct,
            int incomeHedgePct,
            int growthPct,
            int alternativePct
    ) {
        this.mascotName = mascotName;
        this.profileLabel = profileLabel;
        this.description = description;
        this.defensivePct = defensivePct;
        this.incomeHedgePct = incomeHedgePct;
        this.growthPct = growthPct;
        this.alternativePct = alternativePct;
    }

    public String getMascotName() {
        return mascotName;
    }

    public String getProfileLabel() {
        return profileLabel;
    }

    public String getDescription() {
        return description;
    }

    public Map<AssetAllocationGroup, BigDecimal> defaultTargetAllocation() {
        Map<AssetAllocationGroup, BigDecimal> map = new EnumMap<>(AssetAllocationGroup.class);
        map.put(AssetAllocationGroup.DEFENSIVE, BigDecimal.valueOf(defensivePct));
        map.put(AssetAllocationGroup.INCOME_HEDGE, BigDecimal.valueOf(incomeHedgePct));
        map.put(AssetAllocationGroup.GROWTH, BigDecimal.valueOf(growthPct));
        map.put(AssetAllocationGroup.ALTERNATIVE, BigDecimal.valueOf(alternativePct));
        return map;
    }

    public static MascotProfileType fromScore(int score) {
        int clamped = Math.max(0, Math.min(100, score));
        if (clamped <= 20) return TURTLE_CONSERVATIVE;
        if (clamped <= 40) return BEAVER_CAUTIOUS;
        if (clamped <= 60) return OWL_BALANCED;
        if (clamped <= 80) return FOX_GROWTH;
        return EAGLE_AGGRESSIVE;
    }
}
