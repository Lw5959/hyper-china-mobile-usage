package local.cmcc.usage;

import static local.cmcc.usage.ManualTraffic.Unit.GB;
import static local.cmcc.usage.ManualTraffic.Unit.MB;
import static local.cmcc.usage.ManualTraffic.Unit.TB;

public final class ManualTrafficTest {
    public static void main(String[] args) {
        expect("20", "2.25", "", "20/2.25/17.75");
        expect("20", "", "17.75", "20/2.25/17.75");
        expect("", "2.25", "17.75", "20/2.25/17.75");
        expect("20", "２，２５", "17.75", "20/2.25/17.75");
        expect("20", "22.50", "0", "20/22.5/0");
        expect("0", "", "0", "0/0/0");
        reject("20", "", "");
        reject("20", "2.25", "18");
        reject("20", "", "21");
        reject("-10", "2", "");
        reject("2e1", "2", "");
        reject("", "1048576", "1");
        ManualTraffic mixed = ManualTraffic.parse("1", TB, "512", MB, "", GB);
        check(mixed, "1/512/1023.5");
        check(ManualTraffic.decode(mixed.encode()), "1/512/1023.5");
        check(ManualTraffic.decode("20|2.25"), "20/2.25/17.75");
        check(ManualTraffic.parse("", TB, "512", MB, "1023.5", GB), "1/512/1023.5");
        check(ManualTraffic.parse("1", TB, "", MB, "1023.5", GB), "1/512/1023.5");
        ManualTraffic panel = ManualTraffic.parse("2", TB, "1", TB, "1", TB);
        if (panel.panelUnit() != 3 || !"1024".equals(panel.panelRemaining())) throw new AssertionError("TB 控制中心换算");
        ManualTraffic megabytes = ManualTraffic.parse("1", GB, "512", MB, "", MB);
        if (megabytes.panelUnit() != 2 || !"512".equals(megabytes.panelRemaining())) throw new AssertionError("MB 控制中心换算");
        if (ManualBalance.parse("114.94") != 11494 || ManualBalance.parse("-3.07") != -307
                || ManualBalance.parse("0") != 0) throw new AssertionError("自定义话费金额");
        for (String invalid : new String[]{"", "五元", "20元", "1e2", "0.001", "1.2.3"}) {
            try {
                ManualBalance.parse(invalid);
                throw new AssertionError("接受了无效的话费");
            } catch (IllegalArgumentException expected) {
                // 保存时拒绝无效的数值。
            }
        }
        Carrier broadnet = Carrier.forSim("460", "15");
        if (broadnet != Carrier.BROADNET || broadnet.supportsAutomatic() || Carrier.forPackage("other") != null) {
            throw new AssertionError("中国广电手动模式");
        }
        System.out.println("通过手动流量混合单位、旧配置、话费和中国广电识别检查");
    }

    private static void expect(String total, String used, String remaining, String expected) {
        check(ManualTraffic.parse(total, GB, used, GB, remaining, GB), expected);
    }

    private static void check(ManualTraffic value, String expected) {
        String actual = ManualTraffic.display(value.total()) + "/" + ManualTraffic.display(value.used())
                + "/" + ManualTraffic.display(value.remaining());
        if (!expected.equals(actual)) throw new AssertionError(actual);
    }

    private static void reject(String total, String used, String remaining) {
        try {
            ManualTraffic.parse(total, GB, used, GB, remaining, GB);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("接受了无效的流量额度");
    }
}
