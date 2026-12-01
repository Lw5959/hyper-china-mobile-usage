package local.cmcc.usage;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.regex.Pattern;

final class ManualBalance {
    private static final Pattern AMOUNT = Pattern.compile("-?[0-9]{1,9}(?:\\.[0-9]{1,2})?");

    static long parse(String input) {
        String amount = Normalizer.normalize(input, Normalizer.Form.NFKC).replace(',', '.').trim();
        if (!AMOUNT.matcher(amount).matches()) {
            throw new IllegalArgumentException("请输入话费余额，最多两位小数，欠费可填负数");
        }
        // 和运营商余额一样按分保存，控制中心可直接使用同一字段。
        return new BigDecimal(amount).movePointRight(2).longValueExact();
    }

    static String display(long cents) {
        return BigDecimal.valueOf(cents, 2).toPlainString();
    }

    private ManualBalance() {}
}
