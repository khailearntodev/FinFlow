package com.finflow.core.settlement.service;

import com.finflow.core.enums.ExpenseStatus;
import com.finflow.core.enums.RoleEnum;
import com.finflow.core.enums.SettlementBillStatusEnum;
import com.finflow.core.enums.SettlementStatusEnum;
import com.finflow.core.exception.SettlementException;
import com.finflow.core.expense.domain.Expense;
import com.finflow.core.expense.domain.ExpenseParticipant;
import com.finflow.core.expense.repository.ExpenseRepository;
import com.finflow.core.family.domain.Family;
import com.finflow.core.family.domain.User;
import com.finflow.core.family.repository.FamilyRepository;
import com.finflow.core.family.repository.UserRepository;
import com.finflow.core.notification.service.EmailService;
import com.finflow.core.settlement.domain.Settlement;
import com.finflow.core.settlement.domain.SettlementBill;
import com.finflow.core.settlement.dto.BillDetail;
import com.finflow.core.settlement.dto.SettlementCreateRequest;
import com.finflow.core.settlement.dto.SettlementResponse;
import com.finflow.core.settlement.repository.SettlementBillRepository;
import com.finflow.core.settlement.repository.SettlementRepository;
import com.finflow.core.storage.service.StorageService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SettlementZeroBalanceTest {

    @Mock
    private SettlementRepository settlementRepository;
    @Mock
    private SettlementBillRepository settlementBillRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private FamilyRepository familyRepository;
    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private StorageService storageService;
    @Mock
    private EmailService emailService;

    @InjectMocks
    private SettlementService settlementService;

    @Test
    @DisplayName("createSettlement keeps zero-balance member, auto-completes their bill without VietQR, and keeps settlement PENDING when others owe")
    void createSettlement_autoCompletesZeroMemberBillWithoutQr() {
        UUID familyId = UUID.randomUUID();
        User head = User.builder().id(UUID.randomUUID()).email("head@gmail.com").fullName("Chủ Hộ")
                .role(RoleEnum.HEAD).bankCode("MB").bankAccountNumber("1111").bankAccountName("CHU HO").build();
        User activeMember = User.builder().id(UUID.randomUUID()).email("active@gmail.com").fullName("Thành Viên A")
                .role(RoleEnum.USER).build();
        User zeroMember = User.builder().id(UUID.randomUUID()).email("zero@gmail.com").fullName("Thành Viên B")
                .role(RoleEnum.USER).build();

        Family family = Family.builder().id(familyId).name("Gia đình").members(List.of(head, activeMember, zeroMember)).build();

        Expense expense = Expense.builder()
                .id(UUID.randomUUID())
                .familyId(familyId)
                .title("Đi siêu thị")
                .amount(new BigDecimal("200000"))
                .paidByUserId(head.getId().toString())
                .status(ExpenseStatus.PENDING)
                .expenseDate(LocalDate.of(2026, 12, 10))
                .build();
        expense.setParticipants(List.of(
                new ExpenseParticipant(expense, head.getId()),
                new ExpenseParticipant(expense, activeMember.getId())
        ));

        when(userRepository.findByEmail("head@gmail.com")).thenReturn(Optional.of(head));
        when(familyRepository.findById(familyId)).thenReturn(Optional.of(family));
        when(settlementRepository.findByFamilyIdAndMonthAndYear(familyId, 12, 2026)).thenReturn(Optional.empty());
        when(expenseRepository.findByFamilyId(familyId)).thenReturn(List.of(expense));
        when(settlementRepository.save(any(Settlement.class))).thenAnswer(inv -> {
            Settlement s = inv.getArgument(0);
            if (s.getId() == null) s.setId(UUID.randomUUID());
            return s;
        });
        when(settlementBillRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        SettlementResponse response = settlementService.createSettlement(
                SettlementCreateRequest.builder()
                        .familyId(familyId.toString())
                        .holdEmail("head@gmail.com")
                        .month(12)
                        .year(2026)
                        .build());

        assertThat(response.getStatus()).isEqualTo(SettlementStatusEnum.PENDING);
        assertThat(response.getBills()).hasSize(3);

        BillDetail zeroBill = response.getBills().stream()
                .filter(b -> "zero@gmail.com".equals(b.getUserEmail()))
                .findFirst().orElseThrow();
        assertThat(zeroBill.getAmount()).isEqualByComparingTo("0");
        assertThat(zeroBill.getStatus()).isEqualTo(SettlementBillStatusEnum.COMPLETED);
        assertThat(zeroBill.getQrImageUrl()).isNull();

        ArgumentCaptor<String> zeroEmailBody = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmailAfterCommit(eq("zero@gmail.com"), any(), zeroEmailBody.capture());
        assertThat(zeroEmailBody.getValue()).contains("cân bằng công nợ");
        assertThat(zeroEmailBody.getValue()).doesNotContain("nộp minh chứng");
    }

    @Test
    @DisplayName("createSettlement automatically marks entire Settlement COMPLETED when every member nets to 0")
    void createSettlement_allZeroBills_completesWholeSettlement() {
        UUID familyId = UUID.randomUUID();
        User head = User.builder().id(UUID.randomUUID()).email("head@gmail.com").fullName("Chủ Hộ").role(RoleEnum.HEAD).build();
        User member = User.builder().id(UUID.randomUUID()).email("member@gmail.com").fullName("Thành Viên").role(RoleEnum.USER).build();
        Family family = Family.builder().id(familyId).name("Gia đình").members(List.of(head, member)).build();

        Expense e1 = Expense.builder().id(UUID.randomUUID()).familyId(familyId).title("Bữa 1")
                .amount(new BigDecimal("100000")).paidByUserId(head.getId().toString())
                .status(ExpenseStatus.PENDING).expenseDate(LocalDate.of(2026, 12, 5)).build();
        e1.setParticipants(List.of(
                new ExpenseParticipant(e1, head.getId()),
                new ExpenseParticipant(e1, member.getId())
        ));

        Expense e2 = Expense.builder().id(UUID.randomUUID()).familyId(familyId).title("Bữa 2")
                .amount(new BigDecimal("100000")).paidByUserId(member.getId().toString())
                .status(ExpenseStatus.PENDING).expenseDate(LocalDate.of(2026, 12, 6)).build();
        e2.setParticipants(List.of(
                new ExpenseParticipant(e2, head.getId()),
                new ExpenseParticipant(e2, member.getId())
        ));

        when(userRepository.findByEmail("head@gmail.com")).thenReturn(Optional.of(head));
        when(familyRepository.findById(familyId)).thenReturn(Optional.of(family));
        when(settlementRepository.findByFamilyIdAndMonthAndYear(familyId, 12, 2026)).thenReturn(Optional.empty());
        when(expenseRepository.findByFamilyId(familyId)).thenReturn(List.of(e1, e2));
        when(settlementRepository.save(any(Settlement.class))).thenAnswer(inv -> {
            Settlement s = inv.getArgument(0);
            if (s.getId() == null) s.setId(UUID.randomUUID());
            return s;
        });
        when(settlementBillRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        SettlementResponse response = settlementService.createSettlement(
                SettlementCreateRequest.builder()
                        .familyId(familyId.toString())
                        .holdEmail("head@gmail.com")
                        .month(12)
                        .year(2026)
                        .build());

        assertThat(response.getStatus()).isEqualTo(SettlementStatusEnum.COMPLETED);
        assertThat(response.getBills()).allMatch(b -> b.getStatus() == SettlementBillStatusEnum.COMPLETED);
    }

    @Test
    @DisplayName("cancelSettlement still succeeds when only zero-balance bills are COMPLETED and non-zero bills are PENDING")
    void cancelSettlement_allowsCancelWhenOnlyZeroBillsCompleted() {
        UUID familyId = UUID.randomUUID();
        UUID settlementId = UUID.randomUUID();
        Family family = Family.builder().id(familyId).name("Gia đình").build();
        User head = User.builder().id(UUID.randomUUID()).email("head@gmail.com").role(RoleEnum.HEAD).family(family).build();

        Settlement settlement = Settlement.builder().id(settlementId).familyId(familyId)
                .status(SettlementStatusEnum.PENDING).build();
        SettlementBill zeroCompleted = SettlementBill.builder().id(UUID.randomUUID()).settlement(settlement)
                .amount(BigDecimal.ZERO).status(SettlementBillStatusEnum.COMPLETED).build();
        SettlementBill debtorPending = SettlementBill.builder().id(UUID.randomUUID()).settlement(settlement)
                .amount(new BigDecimal("100000")).status(SettlementBillStatusEnum.PENDING).build();
        settlement.setSettlementBills(List.of(zeroCompleted, debtorPending));

        when(userRepository.findByEmail("head@gmail.com")).thenReturn(Optional.of(head));
        when(settlementRepository.findById(settlementId)).thenReturn(Optional.of(settlement));

        String result = settlementService.cancelSettlement(settlementId, "head@gmail.com");

        assertThat(result).contains("Hủy kỳ chốt sổ thành công");
        verify(expenseRepository).unlockExpensesBySettlementId(settlementId);
        verify(settlementRepository).delete(settlement);
    }

    @Test
    @DisplayName("remindPayment rejects zero-balance bills")
    void remindPayment_rejectsZeroBalanceBill() {
        UUID familyId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        Family family = Family.builder().id(familyId).name("Gia đình").build();
        User head = User.builder().id(UUID.randomUUID()).email("head@gmail.com").role(RoleEnum.HEAD).family(family).build();

        Settlement settlement = Settlement.builder().id(UUID.randomUUID()).familyId(familyId).build();
        SettlementBill zeroBill = SettlementBill.builder().id(billId).settlement(settlement)
                .amount(BigDecimal.ZERO).status(SettlementBillStatusEnum.PENDING).build();

        when(userRepository.findByEmail("head@gmail.com")).thenReturn(Optional.of(head));
        when(settlementBillRepository.findWithSettlementById(billId)).thenReturn(Optional.of(zeroBill));

        assertThatThrownBy(() -> settlementService.remindPayment(billId, "head@gmail.com"))
                .isInstanceOf(SettlementException.class);
    }
}
