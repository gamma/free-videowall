package de.gammaproduction.freevideowall;

public class DissolveTest {
    public static void main(String[] args) {
        Dissolve d = new Dissolve();
        assert d.current() == -1;
        d.present(0, 1500);
        assert d.current() == 0 && d.amount(0) == 1;
        // A slow decoder, a skipped entry and a playlist rescan don't change the visible buffer.
        for (long t = 0; t < 9000; t += 16) {
            assert d.current() == 0 && d.next() == 1 && d.amount(t) == 1;
        }
        d.present(9000, 0);
        assert d.current() == 1 && d.amount(9000) == 0;
        assert d.amount(9750) == .5f && d.amount(10500) == 1;
        // Outgoing fade belongs to the old entry, including cuts and wraparound.
        d.present(11500, 500);
        assert d.current() == 0 && d.amount(11500) == 1;
        d.present(12000, 1500);
        assert d.current() == 1 && d.amount(12000) == 0 && d.amount(12250) == .5f;
        for (int i = 0; i < 100; ++i) {
            int target = d.next();
            long start = 14000 + i * 3000L;
            d.present(start, 1500);
            assert d.current() == target && d.amount(start) == 0;
            float last = 0;
            for (int ms = 0; ms <= 2000; ms += 10) {
                float amount = d.amount(start + ms);
                assert amount >= last && amount <= 1;
                last = amount;
            }
            assert last == 1;
        }
        System.out.println("Dissolve tests passed");
    }
}
