package com.bagade.reporting.service;

import com.bagade.billing.entity.PaymentDirection;
import com.bagade.billing.entity.PaymentMode;
import com.bagade.catalog.util.CatalogValues;
import com.bagade.common.util.ReportingDateHelper;
import com.bagade.inventory.entity.StockCondition;
import com.bagade.reporting.dto.BusinessOverviewPointResponse;
import com.bagade.reporting.dto.BusinessOverviewResponse;
import com.bagade.reporting.dto.ExpenseBreakdownItemResponse;
import com.bagade.reporting.dto.TopProductPerformanceResponse;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class BusinessOverviewReportService {

    private static final DateTimeFormatter DAY_LABEL_FMT =
            DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_LABEL_FMT =
            DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int DAILY_BUCKET_THRESHOLD_DAYS = 45;
    private static final int TOP_PRODUCTS_LIMIT = 6;

    private final ZoneId shopZone;

    @PersistenceContext
    private EntityManager entityManager;

    public BusinessOverviewReportService(
            @Value("${app.shop.timezone:Asia/Kolkata}") String shopTimezone) {
        this.shopZone = ZoneId.of(shopTimezone);
    }

    private static final class BucketAcc {
        final String key;
        final String label;
        BigDecimal sales = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal cogs = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        boolean costComplete = true;
        BigDecimal purchases = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal expenses = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);

        BucketAcc(String key, String label) {
            this.key = key;
            this.label = label;
        }
    }

    private static final class ProductAcc {
        final UUID skuId;
        final String skuCode;
        final String productName;
        final String size;
        long unitsSold = 0;
        BigDecimal netSales = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal cogs = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        boolean costComplete = true;

        ProductAcc(UUID skuId, String skuCode, String productName, String size) {
            this.skuId = skuId;
            this.skuCode = skuCode;
            this.productName = productName;
            this.size = size;
        }
    }

    private record PeriodTotals(
            BigDecimal sales,
            BigDecimal cogs,
            boolean costComplete,
            BigDecimal grossProfit,
            BigDecimal purchases,
            BigDecimal expenses,
            BigDecimal netProfit,
            long unitsSold
    ) {}

    @Transactional(readOnly = true)
    public BusinessOverviewResponse getBusinessOverview(LocalDate from, LocalDate to) {
        ReportingDateHelper.validateDateRange(from, to);

        long daysSpan = ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate previousTo = from.minusDays(1);
        LocalDate previousFrom = previousTo.minusDays(daysSpan - 1);

        boolean monthlyBuckets = daysSpan > DAILY_BUCKET_THRESHOLD_DAYS;
        Map<String, BucketAcc> buckets = initializeBuckets(from, to, monthlyBuckets);

        Map<UUID, ProductAcc> products = new LinkedHashMap<>();
        PeriodTotals current = computePeriod(from, to, monthlyBuckets, buckets, products);
        PeriodTotals previous = computePeriod(previousFrom, previousTo, false, null, null);

        Instant start = ReportingDateHelper.startInclusive(from, shopZone);
        Instant end = ReportingDateHelper.endExclusive(to, shopZone);

        long billsCount = queryIssuedBillsCount(start, end);
        BigDecimal avgBillValue = billsCount > 0
                ? current.sales().divide(BigDecimal.valueOf(billsCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);

        BigDecimal[] cashUpi = queryCashAndUpiNetCollected(start, end);
        List<ExpenseBreakdownItemResponse> expenseBreakdown = queryExpenseBreakdown(from, to, current.expenses());
        List<TopProductPerformanceResponse> topProducts = buildTopProducts(products);
        List<BusinessOverviewPointResponse> trend = buildTrendPoints(buckets);

        String grossMarginPercent = computeMarginPercent(current.grossProfit(), current.sales());
        String netMarginPercent = computeMarginPercent(current.netProfit(), current.sales());

        return new BusinessOverviewResponse(
                from,
                to,
                previousFrom,
                previousTo,
                CatalogValues.formatPrice(current.sales()),
                current.costComplete() ? CatalogValues.formatPrice(current.cogs()) : null,
                current.grossProfit() != null ? CatalogValues.formatPrice(current.grossProfit()) : null,
                current.costComplete(),
                CatalogValues.formatPrice(current.purchases()),
                CatalogValues.formatPrice(current.expenses()),
                current.netProfit() != null ? CatalogValues.formatPrice(current.netProfit()) : null,
                billsCount,
                current.unitsSold(),
                CatalogValues.formatPrice(avgBillValue),
                grossMarginPercent,
                netMarginPercent,
                CatalogValues.formatPrice(cashUpi[0]),
                CatalogValues.formatPrice(cashUpi[1]),
                CatalogValues.formatPrice(previous.sales()),
                computeGrowthPercent(current.sales(), previous.sales()),
                previous.netProfit() != null ? CatalogValues.formatPrice(previous.netProfit()) : null,
                computeGrowthPercent(current.netProfit(), previous.netProfit()),
                CatalogValues.formatPrice(previous.purchases()),
                computeGrowthPercent(current.purchases(), previous.purchases()),
                CatalogValues.formatPrice(previous.expenses()),
                computeGrowthPercent(current.expenses(), previous.expenses()),
                trend,
                expenseBreakdown,
                topProducts
        );
    }

    private Map<String, BucketAcc> initializeBuckets(
            LocalDate from,
            LocalDate to,
            boolean monthlyBuckets) {
        Map<String, BucketAcc> map = new LinkedHashMap<>();
        if (monthlyBuckets) {
            YearMonth cur = YearMonth.from(from);
            YearMonth end = YearMonth.from(to);
            while (!cur.isAfter(end)) {
                String key = cur.toString();
                map.put(key, new BucketAcc(key, cur.atDay(1).format(MONTH_LABEL_FMT)));
                cur = cur.plusMonths(1);
            }
        } else {
            LocalDate cur = from;
            while (!cur.isAfter(to)) {
                String key = cur.toString();
                map.put(key, new BucketAcc(key, cur.format(DAY_LABEL_FMT)));
                cur = cur.plusDays(1);
            }
        }
        return map;
    }

    private String bucketKeyFor(LocalDate date, boolean monthlyBuckets) {
        return monthlyBuckets ? YearMonth.from(date).toString() : date.toString();
    }

    private PeriodTotals computePeriod(
            LocalDate from,
            LocalDate to,
            boolean monthlyBuckets,
            Map<String, BucketAcc> buckets,
            Map<UUID, ProductAcc> products) {

        Instant start = ReportingDateHelper.startInclusive(from, shopZone);
        Instant end = ReportingDateHelper.endExclusive(to, shopZone);

        BigDecimal sales = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal cogs = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        boolean costComplete = true;
        long unitsSold = 0L;

        List<Object[]> salesRows = entityManager.createQuery("""
                        SELECT ev.occurredAt, el.quantityDelta, el.lineTotalDelta,
                               s.id, s.skuCode, p.name, s.size
                        FROM BillingEventLine el
                        JOIN el.billingEvent ev
                        JOIN el.sku s
                        JOIN s.product p
                        WHERE ev.occurredAt >= :start AND ev.occurredAt < :end
                        """, Object[].class)
                .setParameter("start", start)
                .setParameter("end", end)
                .getResultList();

        for (Object[] r : salesRows) {
            Instant occurredAt = (Instant) r[0];
            long qtyDelta = ((Number) r[1]).longValue();
            BigDecimal totalDelta = (BigDecimal) r[2];
            unitsSold += qtyDelta;
            sales = sales.add(totalDelta);

            if (buckets != null) {
                LocalDate localDate = occurredAt.atZone(shopZone).toLocalDate();
                BucketAcc b = buckets.get(bucketKeyFor(localDate, monthlyBuckets));
                if (b != null) {
                    b.sales = b.sales.add(totalDelta);
                }
            }
            if (products != null) {
                UUID skuId = (UUID) r[3];
                String skuCode = (String) r[4];
                String productName = (String) r[5];
                String size = (String) r[6];
                ProductAcc pAcc = products.computeIfAbsent(
                        skuId, ignored -> new ProductAcc(skuId, skuCode, productName, size));
                pAcc.unitsSold += qtyDelta;
                pAcc.netSales = pAcc.netSales.add(totalDelta);
            }
        }

        List<Object[]> allocRows = entityManager.createQuery("""
                        SELECT br.createdAt, sa.quantity, sa.capturedUnitCost, sa.sku.id,
                               sa.sku.skuCode, sa.sku.product.name, sa.sku.size
                        FROM SaleAllocation sa
                        JOIN sa.billLine bl
                        JOIN bl.billRevision br
                        WHERE br.createdAt >= :start AND br.createdAt < :end
                        """, Object[].class)
                .setParameter("start", start)
                .setParameter("end", end)
                .getResultList();

        for (Object[] r : allocRows) {
            Instant createdAt = (Instant) r[0];
            long qty = ((Number) r[1]).longValue();
            BigDecimal unitCost = (BigDecimal) r[2];
            UUID skuId = (UUID) r[3];

            BucketAcc b = buckets != null
                    ? buckets.get(bucketKeyFor(createdAt.atZone(shopZone).toLocalDate(), monthlyBuckets))
                    : null;
            ProductAcc pAcc = products != null
                    ? products.computeIfAbsent(
                            skuId, ignored -> new ProductAcc(skuId, (String) r[4], (String) r[5], (String) r[6]))
                    : null;

            if (unitCost == null) {
                costComplete = false;
                if (b != null) b.costComplete = false;
                if (pAcc != null) pAcc.costComplete = false;
            } else {
                BigDecimal lineCost = unitCost.multiply(BigDecimal.valueOf(qty));
                cogs = cogs.add(lineCost);
                if (b != null) b.cogs = b.cogs.add(lineCost);
                if (pAcc != null) pAcc.cogs = pAcc.cogs.add(lineCost);
            }
        }

        List<Object[]> reversalRows = entityManager.createQuery("""
                        SELECT be.occurredAt, r.quantity, r.capturedUnitCost, r.sku.id,
                               r.sku.skuCode, r.sku.product.name, r.sku.size
                        FROM SaleAllocationReversal r
                        JOIN r.billingEvent be
                        WHERE be.occurredAt >= :start AND be.occurredAt < :end
                          AND r.disposition = :sellable
                        """, Object[].class)
                .setParameter("start", start)
                .setParameter("end", end)
                .setParameter("sellable", StockCondition.SELLABLE)
                .getResultList();

        for (Object[] r : reversalRows) {
            Instant occurredAt = (Instant) r[0];
            long revQty = ((Number) r[1]).longValue();
            BigDecimal unitCost = (BigDecimal) r[2];
            UUID skuId = (UUID) r[3];

            BucketAcc b = buckets != null
                    ? buckets.get(bucketKeyFor(occurredAt.atZone(shopZone).toLocalDate(), monthlyBuckets))
                    : null;
            ProductAcc pAcc = products != null
                    ? products.computeIfAbsent(
                            skuId, ignored -> new ProductAcc(skuId, (String) r[4], (String) r[5], (String) r[6]))
                    : null;

            if (unitCost == null) {
                costComplete = false;
                if (b != null) b.costComplete = false;
                if (pAcc != null) pAcc.costComplete = false;
            } else {
                BigDecimal recoveredCost = unitCost.multiply(BigDecimal.valueOf(revQty));
                cogs = cogs.subtract(recoveredCost);
                if (b != null) b.cogs = b.cogs.subtract(recoveredCost);
                if (pAcc != null) pAcc.cogs = pAcc.cogs.subtract(recoveredCost);
            }
        }

        BigDecimal purchases = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        List<Object[]> purchaseRows = entityManager.createQuery("""
                        SELECT sr.receivedDate, COALESCE(SUM(l.quantity * l.unitCost), 0)
                        FROM StockReceiptLine l
                        JOIN l.stockReceipt sr
                        WHERE sr.receivedDate >= :fromDate AND sr.receivedDate <= :toDate
                        GROUP BY sr.receivedDate
                        """, Object[].class)
                .setParameter("fromDate", from)
                .setParameter("toDate", to)
                .getResultList();

        for (Object[] r : purchaseRows) {
            LocalDate recDate = (LocalDate) r[0];
            BigDecimal amt = ((BigDecimal) r[1]).setScale(2, RoundingMode.HALF_UP);
            purchases = purchases.add(amt);
            if (buckets != null) {
                BucketAcc b = buckets.get(bucketKeyFor(recDate, monthlyBuckets));
                if (b != null) b.purchases = b.purchases.add(amt);
            }
        }

        BigDecimal expenses = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        List<Object[]> expenseRows = entityManager.createQuery("""
                        SELECT e.expenseDate, COALESCE(SUM(e.amount), 0)
                        FROM Expense e
                        WHERE e.expenseDate >= :fromDate AND e.expenseDate <= :toDate
                        GROUP BY e.expenseDate
                        """, Object[].class)
                .setParameter("fromDate", from)
                .setParameter("toDate", to)
                .getResultList();

        for (Object[] r : expenseRows) {
            LocalDate expDate = (LocalDate) r[0];
            BigDecimal amt = ((BigDecimal) r[1]).setScale(2, RoundingMode.HALF_UP);
            expenses = expenses.add(amt);
            if (buckets != null) {
                BucketAcc b = buckets.get(bucketKeyFor(expDate, monthlyBuckets));
                if (b != null) b.expenses = b.expenses.add(amt);
            }
        }

        BigDecimal grossProfit = costComplete ? sales.subtract(cogs) : null;
        BigDecimal netProfit = grossProfit != null ? grossProfit.subtract(expenses) : null;

        return new PeriodTotals(
                sales.setScale(2, RoundingMode.HALF_UP),
                cogs.setScale(2, RoundingMode.HALF_UP),
                costComplete,
                grossProfit != null ? grossProfit.setScale(2, RoundingMode.HALF_UP) : null,
                purchases.setScale(2, RoundingMode.HALF_UP),
                expenses.setScale(2, RoundingMode.HALF_UP),
                netProfit != null ? netProfit.setScale(2, RoundingMode.HALF_UP) : null,
                unitsSold
        );
    }

    private long queryIssuedBillsCount(Instant start, Instant end) {
        Long count = entityManager.createQuery("""
                        SELECT COUNT(DISTINCT ev.bill.id)
                        FROM BillingEvent ev
                        WHERE ev.eventType = com.bagade.billing.entity.BillingEventType.ISSUE
                          AND ev.occurredAt >= :start AND ev.occurredAt < :end
                        """, Long.class)
                .setParameter("start", start)
                .setParameter("end", end)
                .getSingleResult();
        return count != null ? count : 0L;
    }

    private BigDecimal[] queryCashAndUpiNetCollected(Instant start, Instant end) {
        BigDecimal cash = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal upi = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);

        List<Object[]> rows = entityManager.createQuery("""
                        SELECT p.mode, p.direction, COALESCE(SUM(p.amount), 0)
                        FROM PaymentEntry p
                        WHERE p.postedAt >= :start AND p.postedAt < :end
                        GROUP BY p.mode, p.direction
                        """, Object[].class)
                .setParameter("start", start)
                .setParameter("end", end)
                .getResultList();

        for (Object[] r : rows) {
            PaymentMode mode = (PaymentMode) r[0];
            PaymentDirection dir = (PaymentDirection) r[1];
            BigDecimal sum = ((BigDecimal) r[2]).setScale(2, RoundingMode.HALF_UP);
            BigDecimal signed = dir == PaymentDirection.PAYMENT ? sum : sum.negate();
            if (mode == PaymentMode.CASH) {
                cash = cash.add(signed);
            } else {
                upi = upi.add(signed);
            }
        }
        return new BigDecimal[]{cash, upi};
    }

    private List<ExpenseBreakdownItemResponse> queryExpenseBreakdown(
            LocalDate from,
            LocalDate to,
            BigDecimal totalExpenses) {
        List<Object[]> rows = entityManager.createQuery("""
                        SELECT e.category, COALESCE(SUM(e.amount), 0)
                        FROM Expense e
                        WHERE e.expenseDate >= :fromDate AND e.expenseDate <= :toDate
                        GROUP BY e.category
                        ORDER BY SUM(e.amount) DESC
                        """, Object[].class)
                .setParameter("fromDate", from)
                .setParameter("toDate", to)
                .getResultList();

        List<ExpenseBreakdownItemResponse> items = new ArrayList<>(rows.size());
        for (Object[] r : rows) {
            String category = (String) r[0];
            BigDecimal amt = ((BigDecimal) r[1]).setScale(2, RoundingMode.HALF_UP);
            String share = totalExpenses.compareTo(BigDecimal.ZERO) > 0
                    ? amt.multiply(HUNDRED).divide(totalExpenses, 1, RoundingMode.HALF_UP).toPlainString()
                    : "0.0";
            items.add(new ExpenseBreakdownItemResponse(
                    category,
                    CatalogValues.formatPrice(amt),
                    share
            ));
        }
        return items;
    }

    private List<TopProductPerformanceResponse> buildTopProducts(Map<UUID, ProductAcc> products) {
        return products.values().stream()
                .filter(p -> p.unitsSold > 0 || p.netSales.compareTo(BigDecimal.ZERO) != 0)
                .sorted(Comparator.comparing((ProductAcc p) -> p.netSales, Comparator.reverseOrder())
                        .thenComparing(p -> p.productName, String.CASE_INSENSITIVE_ORDER))
                .limit(TOP_PRODUCTS_LIMIT)
                .map(p -> {
                    BigDecimal gp = p.costComplete ? p.netSales.subtract(p.cogs) : null;
                    return new TopProductPerformanceResponse(
                            p.skuId,
                            p.skuCode,
                            p.productName,
                            p.size,
                            p.unitsSold,
                            CatalogValues.formatPrice(p.netSales),
                            gp != null ? CatalogValues.formatPrice(gp) : null,
                            p.costComplete
                    );
                })
                .toList();
    }

    private List<BusinessOverviewPointResponse> buildTrendPoints(Map<String, BucketAcc> buckets) {
        List<BusinessOverviewPointResponse> list = new ArrayList<>(buckets.size());
        for (BucketAcc b : buckets.values()) {
            BigDecimal netProfit = b.costComplete
                    ? b.sales.subtract(b.cogs).subtract(b.expenses)
                    : null;
            list.add(new BusinessOverviewPointResponse(
                    b.key,
                    b.label,
                    CatalogValues.formatPrice(b.sales),
                    netProfit != null ? CatalogValues.formatPrice(netProfit) : null,
                    b.costComplete,
                    CatalogValues.formatPrice(b.purchases),
                    CatalogValues.formatPrice(b.expenses)
            ));
        }
        return list;
    }

    private String computeMarginPercent(BigDecimal profit, BigDecimal sales) {
        if (profit == null || sales == null || sales.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return profit.multiply(HUNDRED).divide(sales, 1, RoundingMode.HALF_UP).toPlainString();
    }

    private String computeGrowthPercent(BigDecimal current, BigDecimal previous) {
        if (current == null || previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return current.subtract(previous)
                .multiply(HUNDRED)
                .divide(previous.abs(), 1, RoundingMode.HALF_UP)
                .toPlainString();
    }
}
