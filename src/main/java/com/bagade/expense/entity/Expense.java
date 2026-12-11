package com.bagade.expense.entity;

import com.bagade.billing.entity.PaymentMode;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "expense")
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_mode", nullable = false, length = 20)
    private PaymentMode paymentMode;

    @Column(length = 500)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "related_to_type", nullable = false, length = 20)
    private ExpenseRelatedToType relatedToType = ExpenseRelatedToType.SHOP;

    @Column(name = "related_party_name", length = 150)
    private String relatedPartyName;

    @Column(name = "employee_id")
    private UUID employeeId;

    @Column(name = "customer_id")
    private UUID customerId;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    public Expense() {
    }

    public Expense(
            LocalDate expenseDate,
            String category,
            BigDecimal amount,
            PaymentMode paymentMode,
            String notes,
            ExpenseRelatedToType relatedToType,
            String relatedPartyName,
            UUID employeeId,
            UUID customerId,
            Instant createdAt,
            UUID createdBy) {
        this.expenseDate = expenseDate;
        this.category = category;
        this.amount = amount;
        this.paymentMode = paymentMode;
        this.notes = notes;
        this.relatedToType = relatedToType != null ? relatedToType : ExpenseRelatedToType.SHOP;
        this.relatedPartyName = relatedPartyName;
        this.employeeId = employeeId;
        this.customerId = customerId;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
        this.createdBy = createdBy;
    }

    public Expense(
            LocalDate expenseDate,
            String category,
            BigDecimal amount,
            PaymentMode paymentMode,
            String notes,
            Instant createdAt,
            UUID createdBy) {
        this(expenseDate, category, amount, paymentMode, notes, ExpenseRelatedToType.SHOP, null, null, null, createdAt, createdBy);
    }

    public void setExpenseDate(LocalDate expenseDate) {
        this.expenseDate = expenseDate;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public void setPaymentMode(PaymentMode paymentMode) {
        this.paymentMode = paymentMode;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public ExpenseRelatedToType getRelatedToType() {
        return relatedToType;
    }

    public void setRelatedToType(ExpenseRelatedToType relatedToType) {
        this.relatedToType = relatedToType != null ? relatedToType : ExpenseRelatedToType.SHOP;
    }

    public String getRelatedPartyName() {
        return relatedPartyName;
    }

    public void setRelatedPartyName(String relatedPartyName) {
        this.relatedPartyName = relatedPartyName;
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(UUID employeeId) {
        this.employeeId = employeeId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public void setCustomerId(UUID customerId) {
        this.customerId = customerId;
    }

    public void touchUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public String getCategory() {
        return category;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentMode getPaymentMode() {
        return paymentMode;
    }

    public String getNotes() {
        return notes;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Expense that)) return false;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
