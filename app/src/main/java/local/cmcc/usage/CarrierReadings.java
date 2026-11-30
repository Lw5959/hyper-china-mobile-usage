package local.cmcc.usage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CarrierReadings {
    private static final int MAX_TEXT_LENGTH = 140;
    private static final int MAX_QUERY_DESCRIPTION_LENGTH = 2048;
    private static final String NUMBER = "(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,12})(?:\\.[0-9]{1,4})?";
    private static final String SIZE_VALUE = "(" + NUMBER + ")\\s*(TB|GB|MB|KB|B)";
    private static final String SIZE = SIZE_VALUE + "\\b";
    private static final String MOBILE_TRAFFIC_LABEL = "国内通用流量";
    private static final String FIELD_SEPARATOR = "[\\s,:|、·]*";
    private static final String TRAFFIC_AMOUNT_END = "(?![a-z0-9.]|\\s*/)";
    private static final String MOBILE_REMAIN = "剩余\\s*:?\\s*(?:" + SIZE_VALUE + "|0)" + TRAFFIC_AMOUNT_END;
    private static final String SUMMARY_USED = "已用\\s*:?\\s*" + SIZE_VALUE + TRAFFIC_AMOUNT_END;
    private static final Pattern MOBILE_TRAFFIC = Pattern.compile(MOBILE_TRAFFIC_LABEL + FIELD_SEPARATOR
            + "(?:" + MOBILE_REMAIN + FIELD_SEPARATOR + SUMMARY_USED
            + "|" + SUMMARY_USED + FIELD_SEPARATOR + MOBILE_REMAIN + ")", Pattern.CASE_INSENSITIVE);
    private static final Pattern MOBILE_TRAFFIC_DETAILS = Pattern.compile(
            "^(?:共享流量(?=$|\\s|[:|]|剩余|我已使用)|我已使用|流量封顶|可共享|(?:激活|失效)时间)");
    private static final String YUAN_VALUE = "(?:¥\\s*)?(-?" + NUMBER + ")\\s*元?";
    private static final Pattern YUAN = Pattern.compile(YUAN_VALUE);
    private static final Pattern MOBILE_BALANCE = Pattern.compile(
            "(?:账户可用余额|通用余额)\\s*\\(\\s*元\\s*\\)\\s*:?\\s*"
                    + "(?:(?:\\?|(?:账户可用)?余额说明|说明)\\s*){0,2}" + YUAN_VALUE
                    + "\\s*(?:充值\\s*[>›]?\\s*)?(?=$|本月已消费|其他余额|信控额度)");
    private static final Pattern MOBILE_QUERY_TITLE = Pattern.compile(
            "^(?:(?:返回|关闭|更多)[\\s,|:、·]*)*(余量查询|余额查询)(?=$|[\\s,|:、·])");
    private static final Pattern MOBILE_SECTIONS = Pattern.compile(
            "(?<!\\p{sc=Han})(?:(?:账户可用余额|通用余额)(?=\\s*\\(|$)"
                    + "|(?:国内通用流量|共享流量|我已使用|定向流量|流量封顶|通话|通用账本|本月已消费|其他余额|信控额度|温馨提示)"
                    + "(?=$|[^\\p{sc=Han}]|剩余|已用))");
    private static final Pattern LINE_BREAK = Pattern.compile("\\R");
    private static final Pattern CIRCLED_NUMBERS = Pattern.compile("[①-⑳]");
    private static final List<String> MOBILE_MARKERS = List.of(
            "余量查询", "余额查询", "国内通用流量", "账户可用余额", "通用余额", "本月已消费", "通用账本");
    private static final Pattern TELECOM_REMAIN = Pattern.compile("本月剩余\\s*:?\\s*" + SIZE,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TELECOM_USAGE = Pattern.compile("已用\\s*:?\\s*" + SIZE
            + "\\s*\\|?\\s*总量\\s*:?\\s*" + SIZE, Pattern.CASE_INSENSITIVE);
    private static final Pattern DISPLAYED_YUAN = Pattern.compile("¥\\s*-?" + NUMBER + "(?:\\s*元)?|"
            + "-?" + NUMBER + "\\s*元");
    private static final Pattern UNICOM_TRAFFIC_TABS = Pattern.compile(
            "流量" + FIELD_SEPARATOR + "语音" + FIELD_SEPARATOR + "短信");
    private static final String UNICOM_QUOTA = "(剩余|超出)\\s*:?\\s*(?:" + SIZE_VALUE + "|0(?!\\s*[a-z0-9.]))"
            + TRAFFIC_AMOUNT_END;
    private static final Pattern UNICOM_TRAFFIC = Pattern.compile("(?<!\\p{sc=Han})通用流量" + FIELD_SEPARATOR
            + "(?:\\?" + FIELD_SEPARATOR + ")?(?:" + UNICOM_QUOTA + FIELD_SEPARATOR + SUMMARY_USED
            + "|" + SUMMARY_USED + FIELD_SEPARATOR + UNICOM_QUOTA + ")", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNICOM_BALANCE = Pattern.compile("(?<!\\p{sc=Han})剩余话费" + FIELD_SEPARATOR
            + YUAN_VALUE + FIELD_SEPARATOR + "去交费");
    private static final List<String> UNITS = Arrays.asList("B", "KB", "MB", "GB", "TB");

    final String account;
    final String trafficValue;
    final int trafficUnit;
    final String totalGb;
    final long totalBytes;
    final long usedBytes;
    final Long balanceCents;

    private CarrierReadings(String account, String trafficValue, int trafficUnit, String totalGb,
                            long totalBytes, long usedBytes, Long balanceCents) {
        this.account = account;
        this.trafficValue = trafficValue;
        this.trafficUnit = trafficUnit;
        this.totalGb = totalGb;
        this.totalBytes = totalBytes;
        this.usedBytes = usedBytes;
        this.balanceCents = balanceCents;
    }

    static CarrierReadings parse(Carrier carrier, List<String> input) {
        // 首页卡片、充值页和套餐明细有相似数字。只承认查询页自己的汇总。
        if (carrier == Carrier.MOBILE) {
            List<String> fields = mobileFields(input);
            if (fields.contains(carrier.trafficPage)) return mobileTraffic(fields);
            if (!fields.contains(carrier.balancePage)) return null;
            CarrierReadings balance = balanceFromPage(normalize(input));
            return balance != null ? balance : balanceFromPage(fields);
        }
        if (carrier == Carrier.UNICOM) return unicomFromPage(normalize(input, MAX_QUERY_DESCRIPTION_LENGTH));
        List<String> text = normalize(input);
        if (carrier == Carrier.TELECOM) {
            if (text.stream().anyMatch(line -> line.contains("当前查询过于频繁"))) return null;
            if (text.contains(carrier.trafficPage)) return telecomTraffic(text);
            if (text.contains(carrier.balancePage) && text.contains("余额说明")) {
                return balanceBeforeAction(text, carrier.balancePage, "去充值");
            }
        }
        return null;
    }

    static String homeAccount(Carrier carrier, List<String> input) {
        List<String> text = normalize(input, carrier == Carrier.UNICOM ? MAX_QUERY_DESCRIPTION_LENGTH : MAX_TEXT_LENGTH);
        if (!text.contains(carrier.balancePage) || !text.contains("剩余通用流量")) return null;
        int before;
        if (carrier == Carrier.TELECOM) {
            before = text.indexOf("切换号码");
            if (before < 0) before = text.indexOf("切换");
        } else if (carrier == Carrier.UNICOM && !hasQueryTime(text)) {
            before = text.indexOf(carrier.balancePage);
        } else {
            return null;
        }
        return before < 0 ? null : AccountPhone.inHeader(text, before);
    }

    private static boolean hasQueryTime(List<String> text) {
        return text.stream().anyMatch(line -> line.contains("查询时间"));
    }

    private static List<String> normalize(List<String> input) {
        return normalize(input, MAX_TEXT_LENGTH);
    }

    private static List<String> normalize(List<String> input, int maxLength) {
        List<String> text = new ArrayList<>(input.size());
        for (String item : input) {
            if (item == null) continue;
            String cleaned = cleanNode(item).trim();
            if (cleaned.length() <= maxLength) addField(text, cleaned);
        }
        return text;
    }

    static String mobileQueryTitle(List<String> input) {
        List<String> fields = mobileFields(input);
        boolean traffic = fields.contains(Carrier.MOBILE.trafficPage);
        boolean balance = fields.contains(Carrier.MOBILE.balancePage);
        if (traffic == balance) return null;
        return traffic ? Carrier.MOBILE.trafficPage : Carrier.MOBILE.balancePage;
    }

    private static List<String> mobileFields(List<String> input) {
        List<String> fields = new ArrayList<>(input.size());
        for (String item : input) {
            if (item == null || item.length() > MAX_QUERY_DESCRIPTION_LENGTH) continue;
            for (String line : LINE_BREAK.split(cleanNode(item))) {
                String content = line.trim();
                Matcher title = MOBILE_QUERY_TITLE.matcher(content);
                if (title.find()) {
                    addField(fields, title.group(1));
                    content = content.substring(title.end());
                }
                // 合并的无障碍描述按查询页的固定标签拆开，避免把后续套餐或账本的数字并入汇总。
                Matcher sections = MOBILE_SECTIONS.matcher(content);
                int start = 0;
                while (sections.find()) {
                    addField(fields, content.substring(start, sections.start()).trim());
                    addField(fields, sections.group());
                    start = sections.end();
                }
                addField(fields, content.substring(start).trim());
            }
        }
        return fields;
    }

    static String mobileEvidence(List<String> input) {
        List<String> fields = mobileFields(input);
        List<String> markers = new ArrayList<>();
        for (String marker : MOBILE_MARKERS) {
            if (fields.contains(marker)) markers.add(marker);
        }
        long longNodes = input.stream().filter(item -> item != null && item.length() > MAX_TEXT_LENGTH).count();
        // 导出只写固定字段名和节点数量，便于区分标题缺失和汇总不全。
        return "文本节点 " + input.size() + "，长文本 " + longNodes + "，标记 "
                + (markers.isEmpty() ? "无" : String.join("、", markers));
    }

    private static String cleanNode(String value) {
        return Normalizer.normalize(CIRCLED_NUMBERS.matcher(value).replaceAll(""), Normalizer.Form.NFKC);
    }

    private static void addField(List<String> text, String value) {
        if (!value.isEmpty() && (text.isEmpty() || !text.get(text.size() - 1).equals(value))) text.add(value);
    }

    private static CarrierReadings mobileTraffic(List<String> text) {
        for (int index = 0; index < text.size(); index++) {
            String title = text.get(index);
            if (MOBILE_TRAFFIC_DETAILS.matcher(title).find()) break;
            if (!title.startsWith(MOBILE_TRAFFIC_LABEL)) continue;
            StringBuilder summary = new StringBuilder(title);
            for (int next = index + 1; next < text.size() && next <= index + 12; next++) {
                String part = text.get(next);
                if (MOBILE_TRAFFIC_DETAILS.matcher(part).find() || part.startsWith(MOBILE_TRAFFIC_LABEL)
                        || part.startsWith("定向流量") || part.startsWith("通话")) break;
                summary.append(' ').append(part);
            }
            // 顶部蓝卡的剩余与已用相邻。共享行和下方单包不能用来补齐两个字段，
            // 尤其是单包的「剩余/总额」，其剩余量前缀看起来和汇总相同。
            Matcher values = MOBILE_TRAFFIC.matcher(summary);
            if (!values.lookingAt()) continue;
            // 前四组用于「剩余、已用」，后四组用于节点顺序互换的情况。
            boolean usedFirst = values.group(5) != null;
            Amount used = amount(values, usedFirst ? 5 : 3);
            if (used == null) continue;
            int remainingGroup = usedFirst ? 7 : 1;
            Amount remaining = values.group(remainingGroup) == null
                    ? new Amount(BigDecimal.ZERO, used.unit) : amount(values, remainingGroup);
            if (remaining != null) return trafficReading(AccountPhone.inHeader(text, index), remaining, used, false);
        }
        return null;
    }

    private static CarrierReadings unicomFromPage(List<String> text) {
        if (!hasQueryTime(text)) return null;
        // 查询页的页签和卡片可能合并成一个节点，也可能把标签、数值和单位逐个上报。
        String page = String.join(" ", text);
        Matcher tabs = UNICOM_TRAFFIC_TABS.matcher(page);
        if (tabs.find()) return unicomTraffic(page, tabs.end());
        if (text.contains("流量") && text.contains("语音") && text.contains("短信")) {
            return unicomTraffic(page, 0);
        }
        // 金额必须位于剩余话费标题和交费按钮之间，避免将下方账单或代金券写进余额。
        Matcher fee = UNICOM_BALANCE.matcher(page);
        if (!fee.find()) return null;
        Long balance = cents(fee.group(1));
        return balance == null ? null : new CarrierReadings(
                AccountPhone.inHeader(List.of(page.substring(0, fee.start())), 1), null, -1, null, -1, -1, balance);
    }

    private static CarrierReadings unicomTraffic(String page, int start) {
        Matcher values = UNICOM_TRAFFIC.matcher(page);
        // 两个字段必须紧跟同一个通用流量标题。专属流量或单包明细不能补齐缺失的字段。
        for (boolean found = values.find(start); found; found = values.find()) {
            boolean usedFirst = values.group(1) == null;
            int quotaLabel = usedFirst ? 8 : 1;
            Amount used = amount(values, usedFirst ? 6 : 4);
            if (used == null) continue;
            Amount quota = values.group(quotaLabel + 1) == null
                    ? new Amount(BigDecimal.ZERO, used.unit) : amount(values, quotaLabel + 1);
            if (quota == null) continue;
            boolean exceeded = "超出".equals(values.group(quotaLabel));
            if (exceeded && quota.gigabytes().compareTo(used.gigabytes()) > 0) continue;
            String account = AccountPhone.inHeader(List.of(page.substring(0, values.start())), 1);
            return trafficReading(account, quota, used, exceeded);
        }
        return null;
    }

    private static CarrierReadings trafficReading(String account, Amount quota, Amount used, boolean exceeded) {
        // 超出量是已用量超过套餐额度的部分，余量按零保存，原始已用量保留给下游判断。
        BigDecimal total = used.gigabytes().add(exceeded ? quota.gigabytes().negate() : quota.gigabytes());
        long usedBytes = used.bytes();
        long totalBytes = usedBytes + (exceeded ? -quota.bytes() : quota.bytes());
        return new CarrierReadings(account, exceeded ? "0" : quota.value.toPlainString(), quota.unit,
                total.setScale(2, RoundingMode.HALF_UP).toPlainString(), totalBytes, usedBytes, null);
    }

    private static CarrierReadings telecomTraffic(List<String> text) {
        int heading = text.indexOf("国内通用流量");
        if (heading < 0) return null;
        StringBuilder area = new StringBuilder();
        for (int index = heading + 1; index < text.size() && index <= heading + 12; index++) {
            String part = text.get(index);
            if (part.contains("失效时间") || part.contains("/共") || part.contains("定向流量")
                    || part.contains("漫游流量")) break;
            area.append(' ').append(part);
        }
        Matcher remain = TELECOM_REMAIN.matcher(area);
        Matcher usage = TELECOM_USAGE.matcher(area);
        if (!remain.find() || !usage.find()) return null;
        Amount remaining = amount(remain, 1);
        Amount used = amount(usage, 1);
        Amount total = amount(usage, 3);
        if (remaining == null || used == null || total == null || used.bytes() > total.bytes()) return null;
        // 电信页有独立总量字段，保留已用和总量的原始精度交给手机管家。
        return new CarrierReadings(AccountPhone.inHeader(text, heading), remaining.value.toPlainString(), remaining.unit,
                total.gigabytes().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                total.bytes(), used.bytes(), null);
    }

    private static CarrierReadings balanceBeforeAction(List<String> text, String label, String action) {
        int heading = text.indexOf(label);
        int stop = text.indexOf(action);
        if (heading < 0 || stop <= heading) return null;
        String area = String.join(" ", text.subList(heading + 1, stop));
        Matcher money = DISPLAYED_YUAN.matcher(area);
        if (!money.find()) return null;
        Long balance = cents(money.group());
        return balance == null ? null
                : new CarrierReadings(AccountPhone.inHeader(text, stop), null, -1, null, -1, -1, balance);
    }

    private static CarrierReadings balanceFromPage(List<String> text) {
        int ledger = text.indexOf("通用账本");
        int summaryEnd = ledger >= 0 ? ledger : text.size();
        for (int index = 0; index < summaryEnd; index++) {
            String title = text.get(index);
            if (!title.startsWith("账户可用余额") && !title.startsWith("通用余额")) continue;
            Long cents = mobileBalanceAt(text, index, summaryEnd);
            if (cents != null) {
                return new CarrierReadings(AccountPhone.inHeader(text, index), null, -1, null, -1, -1, cents);
            }
        }
        return null;
    }

    private static Long mobileBalanceAt(List<String> text, int index, int summaryEnd) {
        // WebView 可能拆开标题和单位，也可能合并整张卡片。按各字段的顺序取顶部汇总。
        StringBuilder summary = new StringBuilder(text.get(index));
        for (int next = index; next < Math.min(summaryEnd, index + 5); next++) {
            if (next > index) summary.append(' ').append(text.get(next));
            Matcher balance = MOBILE_BALANCE.matcher(summary);
            if (balance.lookingAt()) return cents(balance.group(1));
        }
        return null;
    }

    private static Long cents(String text) {
        Matcher balance = YUAN.matcher(text);
        if (!balance.matches()) return null;
        try {
            return decimal(balance.group(1)).movePointRight(2).longValueExact();
        } catch (ArithmeticException ignored) {
            return null;
        }
    }

    private static Amount amount(Matcher match, int group) {
        BigDecimal value = decimal(match.group(group));
        int unit = UNITS.indexOf(match.group(group + 1).toUpperCase(Locale.ROOT));
        // 控制中心支持 B、KB、MB、GB 四种单位，TB 换算为 GB。
        if (unit == 4) {
            value = value.multiply(BigDecimal.valueOf(1024));
            unit = 3;
        }
        if (unit < 0 || value.compareTo(BigDecimal.valueOf(1_048_576)) > 0) return null;
        return new Amount(value, unit);
    }

    private static BigDecimal decimal(String number) {
        return new BigDecimal(number.replace(",", ""));
    }

    private static final class Amount {
        final BigDecimal value;
        final int unit;

        Amount(BigDecimal value, int unit) {
            this.value = value;
            this.unit = unit;
        }

        BigDecimal gigabytes() {
            return value.divide(BigDecimal.valueOf(1024).pow(3 - unit));
        }

        long bytes() {
            // 用同一张查询页的原始单位转成系统字节数，避免经过界面上两位小数的流量总额。
            return value.multiply(BigDecimal.valueOf(1024).pow(unit))
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
        }
    }
}
