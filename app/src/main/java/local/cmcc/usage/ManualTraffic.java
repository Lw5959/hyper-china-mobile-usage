package local.cmcc.usage;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.regex.Pattern;

record ManualTraffic(BigDecimal totalGb, BigDecimal usedGb, Unit totalUnit, Unit usedUnit, Unit remainingUnit) {
    private static final Pattern AMOUNT = Pattern.compile("[0-9]{1,10}(?:\\.[0-9]+)?");
    private static final BigDecimal BASE = BigDecimal.valueOf(1024);
    private static final BigDecimal MAX_GB = BASE.pow(2);

    enum Unit {
        MB, GB, TB;

        BigDecimal toGb(BigDecimal value) {
            return switch (this) {
                case MB -> value.divide(BASE);
                case GB -> value;
                case TB -> value.multiply(BASE);
            };
        }

        BigDecimal fromGb(BigDecimal value) {
            return switch (this) {
                case MB -> value.multiply(BASE);
                case GB -> value;
                case TB -> value.divide(BASE);
            };
        }
    }

    BigDecimal total() {
        return totalUnit.fromGb(totalGb);
    }

    BigDecimal used() {
        return usedUnit.fromGb(usedGb);
    }

    BigDecimal remaining() {
        return remainingUnit.fromGb(remainingGb());
    }

    private BigDecimal remainingGb() {
        return totalGb.subtract(usedGb).max(BigDecimal.ZERO);
    }

    String panelRemaining() {
        // 澎湃移动数据使用 B、KB、MB、GB 四种单位，TB 换算后交给系统显示。
        return display(remainingUnit == Unit.MB ? remaining() : remainingGb());
    }

    int panelUnit() {
        return remainingUnit == Unit.MB ? 2 : 3;
    }

    String encode() {
        return display(totalGb) + "|" + display(usedGb) + "|" + totalUnit + "|" + usedUnit + "|" + remainingUnit;
    }

    static ManualTraffic decode(String saved) {
        String[] fields = saved.split("\\|");
        BigDecimal total = new BigDecimal(fields[0]);
        BigDecimal used = new BigDecimal(fields[1]);
        // v1.4.8 试用包统一用 GB 保存，兼容已经保存的额度。
        return fields.length == 2 ? new ManualTraffic(total, used, Unit.GB, Unit.GB, Unit.GB)
                : new ManualTraffic(total, used, Unit.valueOf(fields[2]), Unit.valueOf(fields[3]),
                        Unit.valueOf(fields[4]));
    }

    static String display(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString();
    }

    static ManualTraffic parse(String totalInput, Unit totalUnit, String usedInput, Unit usedUnit,
                               String remainingInput, Unit remainingUnit) {
        // 统一转换成 GB 精确计算，各输入框可保留自己的单位。
        BigDecimal total = amount(totalInput, totalUnit);
        BigDecimal used = amount(usedInput, usedUnit);
        BigDecimal remaining = amount(remainingInput, remainingUnit);
        if ((total == null && (used == null || remaining == null)) || (used == null && remaining == null)) {
            throw new IllegalArgumentException("请至少填写两项");
        }
        if (total == null) total = used.add(remaining);
        if (used == null) used = total.subtract(remaining);
        if (total.compareTo(MAX_GB) > 0) throw new IllegalArgumentException("流量总额过大");
        if (used.signum() < 0) throw new IllegalArgumentException("剩余流量不能超过流量总额");
        ManualTraffic value = new ManualTraffic(total, used, totalUnit, usedUnit, remainingUnit);
        // 已用超过套餐时余量为零，三项都填写时仍须符合换算结果。
        if (remaining != null && remaining.compareTo(value.remainingGb()) != 0) {
            throw new IllegalArgumentException("三项数值不一致，请核对或留空一项");
        }
        return value;
    }

    private static BigDecimal amount(String input, Unit unit) {
        String cleaned = Normalizer.normalize(input, Normalizer.Form.NFKC).replace(',', '.').trim();
        if (cleaned.isEmpty()) return null;
        if (AMOUNT.matcher(cleaned).matches()) {
            BigDecimal value = unit.toGb(new BigDecimal(cleaned));
            if (value.compareTo(MAX_GB) <= 0) return value;
        }
        throw new IllegalArgumentException("请输入有效的非负流量，最大 1024 TB");
    }
}
