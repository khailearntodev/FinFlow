package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.AssetTransaction;
import com.finflow.core.wealth.domain.NetWorthSnapshot;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.AssetRequest;
import com.finflow.core.wealth.dto.AssetResponse;
import com.finflow.core.wealth.dto.AssetTransactionRequest;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.enums.AssetTransactionType;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.enums.LiquidityLevel;
import com.finflow.core.wealth.repository.AssetTransactionRepository;
import com.finflow.core.wealth.repository.NetWorthSnapshotRepository;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import com.finflow.core.wealth.repository.PersonalLiabilityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class WealthAssetServiceTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock
    private PersonalAssetRepository assetRepository;
    @Mock
    private AssetTransactionRepository transactionRepository;
    @Mock
    private NetWorthSnapshotRepository snapshotRepository;
    @Mock
    private PersonalLiabilityRepository liabilityRepository;

    @InjectMocks
    private WealthAssetService service;

    private User owner;
    private User stranger;
    private final List<PersonalAsset> assets = new ArrayList<>();
    private final List<AssetTransaction> ledger = new ArrayList<>();
    private final List<NetWorthSnapshot> snapshots = new ArrayList<>();

    @BeforeEach
    void setUp() {
        owner = User.builder().id(UUID.randomUUID()).email("owner@gmail.com").build();
        stranger = User.builder().id(UUID.randomUUID()).email("stranger@gmail.com").build();

        lenient().when(assetRepository.save(any(PersonalAsset.class))).thenAnswer(inv -> {
            PersonalAsset asset = inv.getArgument(0);
            if (asset.getId() == null) {
                asset.setId(UUID.randomUUID());
            }
            if (!assets.contains(asset)) {
                assets.add(asset);
            }
            return asset;
        });
        lenient().when(assetRepository.findByIdAndUserId(any(), any())).thenAnswer(inv -> {
            UUID id = inv.getArgument(0);
            UUID userId = inv.getArgument(1);
            return assets.stream()
                    .filter(a -> a.getId().equals(id) && a.getUserId().equals(userId))
                    .findFirst();
        });
        lenient().when(assetRepository.findByUserId(any())).thenAnswer(inv -> {
            UUID userId = inv.getArgument(0);
            return assets.stream().filter(a -> a.getUserId().equals(userId)).toList();
        });
        lenient().when(assetRepository.findByUserIdAndArchivedFalse(any())).thenAnswer(inv -> {
            UUID userId = inv.getArgument(0);
            return assets.stream().filter(a -> a.getUserId().equals(userId) && !a.isArchived()).toList();
        });
        lenient().doAnswer(inv -> {
            assets.remove((PersonalAsset) inv.getArgument(0));
            return null;
        }).when(assetRepository).delete(any(PersonalAsset.class));

        lenient().when(transactionRepository.save(any(AssetTransaction.class))).thenAnswer(inv -> {
            AssetTransaction tx = inv.getArgument(0);
            if (tx.getId() == null) {
                tx.setId(UUID.randomUUID());
            }
            ledger.add(tx);
            return tx;
        });
        lenient().doAnswer(inv -> {
            UUID assetId = inv.getArgument(0);
            UUID userId = inv.getArgument(1);
            ledger.removeIf(tx -> tx.getAssetId().equals(assetId) && tx.getUserId().equals(userId));
            return null;
        }).when(transactionRepository).deleteByAssetIdAndUserId(any(), any());
        lenient().when(transactionRepository
                .findByAssetIdAndUserIdOrderByTransactionDateDescCreatedAtDesc(any(), any())).thenAnswer(inv -> {
            UUID assetId = inv.getArgument(0);
            UUID userId = inv.getArgument(1);
            List<AssetTransaction> result = new ArrayList<>(ledger.stream()
                    .filter(tx -> tx.getAssetId().equals(assetId) && tx.getUserId().equals(userId))
                    .toList());
            java.util.Collections.reverse(result);
            return result;
        });

        lenient().when(snapshotRepository.findByUserIdAndSnapshotYearAndSnapshotMonth(any(), any(), any()))
                .thenAnswer(inv -> snapshots.stream()
                        .filter(s -> s.getUserId().equals(inv.getArgument(0))
                                && s.getSnapshotYear().equals(inv.getArgument(1))
                                && s.getSnapshotMonth().equals(inv.getArgument(2)))
                        .findFirst());
        lenient().when(snapshotRepository.save(any(NetWorthSnapshot.class))).thenAnswer(inv -> {
            NetWorthSnapshot snapshot = inv.getArgument(0);
            if (!snapshots.contains(snapshot)) {
                snapshots.add(snapshot);
            }
            return snapshot;
        });
        lenient().when(snapshotRepository.findTop12ByUserIdOrderBySnapshotYearDescSnapshotMonthDesc(any()))
                .thenAnswer(inv -> snapshots.stream()
                        .filter(s -> s.getUserId().equals(inv.getArgument(0)))
                        .sorted(Comparator.comparing(NetWorthSnapshot::getSnapshotYear)
                                .thenComparing(NetWorthSnapshot::getSnapshotMonth).reversed())
                        .limit(12)
                        .toList());
    }

    private AssetRequest request(String name, AssetType type, String value, String cost) {
        return AssetRequest.builder()
                .name(name)
                .assetType(type)
                .currentValue(new BigDecimal(value))
                .costBasis(cost != null ? new BigDecimal(cost) : null)
                .build();
    }

    private AssetTransactionRequest tx(AssetTransactionType type, String amount) {
        return AssetTransactionRequest.builder().type(type).amount(new BigDecimal(amount)).build();
    }

    // ------------------------------------------------------------------ create

    @Test
    @DisplayName("createAsset stores the asset, logs an INITIAL transaction and writes the monthly snapshot")
    void createAsset_logsInitialAndSnapshot() {
        AssetResponse response = service.createAsset(owner, request("Tiền mặt ví", AssetType.CASH, "10000000", null));

        assertThat(response.getId()).isNotNull();
        assertThat(response.getCostBasis()).isEqualByComparingTo("10000000");
        assertThat(response.getProfitLoss()).isEqualByComparingTo("0");

        assertThat(ledger).hasSize(1);
        assertThat(ledger.get(0).getType()).isEqualTo(AssetTransactionType.INITIAL);
        assertThat(ledger.get(0).getValueAfter()).isEqualByComparingTo("10000000");

        LocalDate today = LocalDate.now(VN);
        assertThat(snapshots).hasSize(1);
        NetWorthSnapshot snapshot = snapshots.get(0);
        assertThat(snapshot.getSnapshotYear()).isEqualTo(today.getYear());
        assertThat(snapshot.getSnapshotMonth()).isEqualTo(today.getMonthValue());
        assertThat(snapshot.getTotalAssets()).isEqualByComparingTo("10000000");
        assertThat(snapshot.getNetWorth()).isEqualByComparingTo("10000000");
        assertThat(snapshot.getBreakdownJson()).contains("\"CASH\":\"10000000.00\"");
    }

    @Test
    @DisplayName("createAsset applies default quantity and liquidity derived from the asset type")
    void createAsset_appliesDefaults() {
        AssetResponse response = service.createAsset(owner, request("Căn hộ", AssetType.REAL_ESTATE, "2000000000", "1500000000"));

        assertThat(response.getQuantity()).isEqualByComparingTo("1");
        assertThat(response.getLiquidityLevel()).isEqualTo(LiquidityLevel.LOW);
        assertThat(response.getAllocationGroup()).isEqualTo(AssetType.REAL_ESTATE.getAllocationGroup());
        assertThat(response.getProfitLoss()).isEqualByComparingTo("500000000");
        assertThat(response.getProfitLossPercent()).isEqualByComparingTo("33.33");
    }

    @Test
    @DisplayName("createAsset rejects a maturity date earlier than the start date")
    void createAsset_invalidDates_throws() {
        AssetRequest request = request("Sổ tiết kiệm", AssetType.SAVINGS, "50000000", null);
        request.setStartDate(LocalDate.of(2026, 5, 10));
        request.setMaturityDate(LocalDate.of(2026, 5, 1));

        assertThatThrownBy(() -> service.createAsset(owner, request)).isInstanceOf(WealthException.class);
        assertThat(assets).isEmpty();
    }

    // ------------------------------------------------------------------ transactions

    @Test
    @DisplayName("DEPOSIT increases both cost basis and current value")
    void deposit_increasesCostAndValue() {
        AssetResponse created = service.createAsset(owner, request("Quỹ chung", AssetType.MUTUAL_FUND, "10000000", "9000000"));

        AssetResponse updated = service.recordTransaction(owner, created.getId(), tx(AssetTransactionType.DEPOSIT, "2000000"));

        assertThat(updated.getCurrentValue()).isEqualByComparingTo("12000000");
        assertThat(updated.getCostBasis()).isEqualByComparingTo("11000000");
        AssetTransaction last = ledger.get(ledger.size() - 1);
        assertThat(last.getType()).isEqualTo(AssetTransactionType.DEPOSIT);
        assertThat(last.getAmountDelta()).isEqualByComparingTo("2000000");
        assertThat(snapshots.get(0).getTotalAssets()).isEqualByComparingTo("12000000");
    }

    @Test
    @DisplayName("WITHDRAW lowers current value and cost basis proportionally")
    void withdraw_reducesProportionally() {
        AssetResponse created = service.createAsset(owner, request("Vàng nhẫn", AssetType.GOLD, "10000000", "8000000"));

        AssetResponse updated = service.recordTransaction(owner, created.getId(), tx(AssetTransactionType.WITHDRAW, "2500000"));

        assertThat(updated.getCurrentValue()).isEqualByComparingTo("7500000");
        assertThat(updated.getCostBasis()).isEqualByComparingTo("6000000");
        assertThat(ledger.get(ledger.size() - 1).getAmountDelta()).isEqualByComparingTo("-2500000");
    }

    @Test
    @DisplayName("WITHDRAW of the full balance zeroes both value and cost basis")
    void withdraw_everything_zeroesCost() {
        AssetResponse created = service.createAsset(owner, request("Tiền mặt", AssetType.CASH, "3000000", "3000000"));

        AssetResponse updated = service.recordTransaction(owner, created.getId(), tx(AssetTransactionType.WITHDRAW, "3000000"));

        assertThat(updated.getCurrentValue()).isEqualByComparingTo("0");
        assertThat(updated.getCostBasis()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("WITHDRAW above the current balance is rejected and nothing changes")
    void withdraw_overBalance_throws() {
        AssetResponse created = service.createAsset(owner, request("Tiền mặt", AssetType.CASH, "1000000", null));
        int ledgerBefore = ledger.size();

        assertThatThrownBy(() -> service.recordTransaction(owner, created.getId(), tx(AssetTransactionType.WITHDRAW, "1000001")))
                .isInstanceOf(WealthException.class);

        assertThat(assets.get(0).getCurrentValue()).isEqualByComparingTo("1000000");
        assertThat(ledger).hasSize(ledgerBefore);
    }

    @Test
    @DisplayName("REVALUE only changes the market value and keeps the cost basis")
    void revalue_keepsCostBasis() {
        AssetResponse created = service.createAsset(owner, request("Cổ phiếu VNM", AssetType.STOCK, "8000000", "8000000"));

        AssetResponse updated = service.recordTransaction(owner, created.getId(), tx(AssetTransactionType.REVALUE, "12000000"));

        assertThat(updated.getCurrentValue()).isEqualByComparingTo("12000000");
        assertThat(updated.getCostBasis()).isEqualByComparingTo("8000000");
        assertThat(updated.getProfitLoss()).isEqualByComparingTo("4000000");
        assertThat(updated.getProfitLossPercent()).isEqualByComparingTo("50");
        assertThat(ledger.get(ledger.size() - 1).getAmountDelta()).isEqualByComparingTo("4000000");
    }

    @Test
    @DisplayName("REVALUE to the same value is rejected")
    void revalue_sameValue_throws() {
        AssetResponse created = service.createAsset(owner, request("Cổ phiếu", AssetType.STOCK, "8000000", null));

        assertThatThrownBy(() -> service.recordTransaction(owner, created.getId(), tx(AssetTransactionType.REVALUE, "8000000")))
                .isInstanceOf(WealthException.class);
    }

    @Test
    @DisplayName("INTEREST increases current value without touching the cost basis")
    void interest_increasesValueOnly() {
        AssetResponse created = service.createAsset(owner, request("Sổ tiết kiệm", AssetType.SAVINGS, "100000000", "100000000"));

        AssetResponse updated = service.recordTransaction(owner, created.getId(), tx(AssetTransactionType.INTEREST, "450000"));

        assertThat(updated.getCurrentValue()).isEqualByComparingTo("100450000");
        assertThat(updated.getCostBasis()).isEqualByComparingTo("100000000");
    }

    @Test
    @DisplayName("INITIAL cannot be recorded manually")
    void transaction_initialType_throws() {
        AssetResponse created = service.createAsset(owner, request("Tiền mặt", AssetType.CASH, "1000000", null));

        assertThatThrownBy(() -> service.recordTransaction(owner, created.getId(), tx(AssetTransactionType.INITIAL, "1")))
                .isInstanceOf(WealthException.class);
    }

    @Test
    @DisplayName("Transaction dated in the future is rejected")
    void transaction_futureDate_throws() {
        AssetResponse created = service.createAsset(owner, request("Tiền mặt", AssetType.CASH, "1000000", null));
        AssetTransactionRequest request = tx(AssetTransactionType.DEPOSIT, "1000");
        request.setTransactionDate(LocalDate.now(VN).plusDays(2));

        assertThatThrownBy(() -> service.recordTransaction(owner, created.getId(), request))
                .isInstanceOf(WealthException.class);
    }

    // ------------------------------------------------------------------ ownership

    @Test
    @DisplayName("Another user cannot record transactions, update, read history or delete someone else's asset")
    void otherUser_cannotTouchAsset() {
        AssetResponse created = service.createAsset(owner, request("Vàng", AssetType.GOLD, "5000000", null));
        int ledgerBefore = ledger.size();

        assertThatThrownBy(() -> service.recordTransaction(stranger, created.getId(), tx(AssetTransactionType.DEPOSIT, "1000")))
                .isInstanceOf(WealthException.class);
        assertThatThrownBy(() -> service.updateAsset(stranger, created.getId(), request("Hack", AssetType.GOLD, "1", null)))
                .isInstanceOf(WealthException.class);
        assertThatThrownBy(() -> service.listTransactions(stranger, created.getId()))
                .isInstanceOf(WealthException.class);
        assertThatThrownBy(() -> service.deleteAsset(stranger, created.getId(), true))
                .isInstanceOf(WealthException.class);

        assertThat(assets).hasSize(1);
        assertThat(assets.get(0).getCurrentValue()).isEqualByComparingTo("5000000");
        assertThat(ledger).hasSize(ledgerBefore);
        assertThat(service.listAssets(stranger, null, true)).isEmpty();
    }

    // ------------------------------------------------------------------ update / archive / delete

    @Test
    @DisplayName("updateAsset keeps the existing cost basis when none is supplied and logs a REVALUE when value changes")
    void updateAsset_keepsCostAndLogsRevalue() {
        AssetResponse created = service.createAsset(owner, request("Vàng", AssetType.GOLD, "10000000", "7000000"));

        AssetResponse updated = service.updateAsset(owner, created.getId(), request("Vàng SJC", AssetType.GOLD, "11000000", null));

        assertThat(updated.getName()).isEqualTo("Vàng SJC");
        assertThat(updated.getCostBasis()).isEqualByComparingTo("7000000");
        assertThat(updated.getCurrentValue()).isEqualByComparingTo("11000000");
        AssetTransaction last = ledger.get(ledger.size() - 1);
        assertThat(last.getType()).isEqualTo(AssetTransactionType.REVALUE);
        assertThat(last.getAmountDelta()).isEqualByComparingTo("1000000");
    }

    @Test
    @DisplayName("Archiving hides the asset from lists and net worth, restoring brings it back")
    void archiveAndRestore_updatesListAndSnapshot() {
        AssetResponse cash = service.createAsset(owner, request("Tiền mặt", AssetType.CASH, "4000000", null));
        service.createAsset(owner, request("Vàng", AssetType.GOLD, "6000000", null));

        service.deleteAsset(owner, cash.getId(), false);

        assertThat(service.listAssets(owner, null, false)).hasSize(1);
        assertThat(service.listAssets(owner, null, true)).hasSize(2);
        assertThat(snapshots.get(0).getTotalAssets()).isEqualByComparingTo("6000000");
        assertThatThrownBy(() -> service.recordTransaction(owner, cash.getId(), tx(AssetTransactionType.DEPOSIT, "1000")))
                .isInstanceOf(WealthException.class);

        service.restoreAsset(owner, cash.getId());

        assertThat(service.listAssets(owner, null, false)).hasSize(2);
        assertThat(snapshots.get(0).getTotalAssets()).isEqualByComparingTo("10000000");
    }

    @Test
    @DisplayName("Permanent delete removes the asset, its history and refreshes the snapshot")
    void permanentDelete_removesAssetAndHistory() {
        AssetResponse cash = service.createAsset(owner, request("Tiền mặt", AssetType.CASH, "4000000", null));
        service.createAsset(owner, request("Vàng", AssetType.GOLD, "6000000", null));

        service.deleteAsset(owner, cash.getId(), true);

        assertThat(assets).hasSize(1);
        assertThat(ledger).allMatch(tx -> !tx.getAssetId().equals(cash.getId()));
        assertThat(snapshots.get(0).getTotalAssets()).isEqualByComparingTo("6000000");
    }

    // ------------------------------------------------------------------ overview

    @Test
    @DisplayName("getOverview aggregates totals, allocation by type/group and top assets")
    void getOverview_aggregatesPortfolio() {
        service.createAsset(owner, request("Tiền mặt", AssetType.CASH, "6000000", "6000000"));
        service.createAsset(owner, request("Vàng", AssetType.GOLD, "4000000", "3000000"));
        service.createAsset(stranger, request("Của người khác", AssetType.STOCK, "999000000", null));

        WealthOverviewResponse overview = service.getOverview(owner);

        assertThat(overview.getTotalAssets()).isEqualByComparingTo("10000000");
        assertThat(overview.getTotalCostBasis()).isEqualByComparingTo("9000000");
        assertThat(overview.getProfitLoss()).isEqualByComparingTo("1000000");
        assertThat(overview.getProfitLossPercent()).isEqualByComparingTo("11.11");
        assertThat(overview.getNetWorth()).isEqualByComparingTo("10000000");
        assertThat(overview.getAssetCount()).isEqualTo(2);

        assertThat(overview.getByType()).extracting(WealthOverviewResponse.AllocationSlice::getKey)
                .containsExactly("CASH", "GOLD");
        assertThat(overview.getByType().get(0).getPercent()).isEqualByComparingTo("60");
        assertThat(overview.getByType().get(1).getPercent()).isEqualByComparingTo("40");
        assertThat(overview.getByGroup()).extracting(WealthOverviewResponse.AllocationSlice::getKey)
                .containsExactly("DEFENSIVE", "INCOME_HEDGE");

        assertThat(overview.getTopAssets()).extracting(AssetResponse::getName).containsExactly("Tiền mặt", "Vàng");
    }

    @Test
    @DisplayName("getOverview adds a live point for the current month when no snapshot exists yet")
    void getOverview_addsLivePointWhenNoSnapshot() {
        PersonalAsset legacy = PersonalAsset.builder()
                .id(UUID.randomUUID())
                .userId(owner.getId())
                .name("Tài sản cũ")
                .assetType(AssetType.CASH)
                .quantity(BigDecimal.ONE)
                .costBasis(new BigDecimal("2000000"))
                .currentValue(new BigDecimal("2000000"))
                .liquidityLevel(LiquidityLevel.HIGH)
                .build();
        assets.add(legacy);

        WealthOverviewResponse overview = service.getOverview(owner);

        LocalDate today = LocalDate.now(VN);
        assertThat(overview.getHistory()).hasSize(1);
        assertThat(overview.getHistory().get(0).getYear()).isEqualTo(today.getYear());
        assertThat(overview.getHistory().get(0).getMonth()).isEqualTo(today.getMonthValue());
        assertThat(overview.getHistory().get(0).getNetWorth()).isEqualByComparingTo("2000000");
    }

    @Test
    @DisplayName("getOverview for a user without assets returns clean zeros")
    void getOverview_emptyPortfolio_returnsZeros() {
        WealthOverviewResponse overview = service.getOverview(owner);

        assertThat(overview.getTotalAssets()).isEqualByComparingTo("0");
        assertThat(overview.getProfitLossPercent()).isEqualByComparingTo("0");
        assertThat(overview.getAssetCount()).isZero();
        assertThat(overview.getByType()).isEmpty();
        assertThat(overview.getHistory()).isEmpty();
        assertThat(overview.getTopAssets()).isEmpty();
        assertThat(overview.getUpcomingMaturities()).isEmpty();
        assertThat(snapshots).isEmpty();
    }

    @Test
    @DisplayName("getOverview surfaces maturing assets even when outside the top 5 largest assets")
    void getOverview_includesMaturingAssetsOutsideTopFive() {
        for (int i = 1; i <= 5; i++) {
            service.createAsset(owner, request("Tài sản lớn " + i, AssetType.STOCK, String.valueOf(100_000_000 * i), null));
        }
        AssetRequest smallSavings = request("Sổ nhỏ sắp đáo hạn", AssetType.SAVINGS, "5000000", null);
        smallSavings.setMaturityDate(LocalDate.now(VN).plusDays(3));
        service.createAsset(owner, smallSavings);

        WealthOverviewResponse overview = service.getOverview(owner);

        assertThat(overview.getTopAssets()).hasSize(5);
        assertThat(overview.getUpcomingMaturities())
                .extracting(AssetResponse::getName)
                .containsExactly("Sổ nhỏ sắp đáo hạn");
    }

    @Test
    @DisplayName("updateAsset on CASH keeps costBasis synced with currentValue (no fake P&L)")
    void updateAsset_cashAlwaysKeepsCostBasisEqualToCurrentValue() {
        AssetResponse created = service.createAsset(owner, request("Ví tiền mặt", AssetType.CASH, "10000000", null));
        AssetResponse updated = service.updateAsset(owner, created.getId(), request("Ví tiền mặt", AssetType.CASH, "15000000", null));

        assertThat(updated.getCurrentValue()).isEqualByComparingTo("15000000");
        assertThat(updated.getCostBasis()).isEqualByComparingTo("15000000");
        assertThat(updated.getProfitLoss()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("recordTransaction DEPOSIT/WITHDRAW updates quantity and unitPrice, and full withdraw zeroes quantity")
    void recordTransaction_updatesQuantityAndZeroesOnFullWithdraw() {
        AssetRequest req = request("Cổ phiếu FPT", AssetType.STOCK, "4700000", "4500000");
        req.setSymbol("FPT");
        req.setQuantity(new BigDecimal("100"));
        req.setUnitPrice(new BigDecimal("47000"));
        AssetResponse created = service.createAsset(owner, req);

        AssetResponse afterBuy = service.recordTransaction(owner, created.getId(), AssetTransactionRequest.builder()
                .type(AssetTransactionType.DEPOSIT)
                .amount(new BigDecimal("5000000"))
                .quantityDelta(new BigDecimal("100"))
                .build());
        assertThat(afterBuy.getQuantity()).isEqualByComparingTo("200");
        assertThat(afterBuy.getCurrentValue()).isEqualByComparingTo("9700000");
        assertThat(afterBuy.getUnitPrice()).isEqualByComparingTo("48500");

        assertThatThrownBy(() -> service.recordTransaction(owner, created.getId(), AssetTransactionRequest.builder()
                .type(AssetTransactionType.WITHDRAW)
                .amount(new BigDecimal("1000000"))
                .quantityDelta(new BigDecimal("999"))
                .build())).isInstanceOf(WealthException.class);

        AssetResponse afterFullWithdraw = service.recordTransaction(owner, created.getId(), AssetTransactionRequest.builder()
                .type(AssetTransactionType.WITHDRAW)
                .amount(new BigDecimal("9700000"))
                .build());
        assertThat(afterFullWithdraw.getCurrentValue()).isEqualByComparingTo("0");
        assertThat(afterFullWithdraw.getQuantity()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("recordTransaction REVALUE recalculates unitPrice when quantity > 0")
    void recordTransaction_revalueUpdatesUnitPrice() {
        AssetRequest req = request("Bitcoin", AssetType.CRYPTO, "100000000", "90000000");
        req.setSymbol("BTC");
        req.setQuantity(new BigDecimal("0.1"));
        req.setUnitPrice(new BigDecimal("1000000000"));
        AssetResponse created = service.createAsset(owner, req);

        AssetResponse revalued = service.recordTransaction(owner, created.getId(), AssetTransactionRequest.builder()
                .type(AssetTransactionType.REVALUE)
                .amount(new BigDecimal("120000000"))
                .build());

        assertThat(revalued.getUnitPrice()).isEqualByComparingTo("1200000000");
    }
}
