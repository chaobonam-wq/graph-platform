package vn.graphplatform.query.cypher.value;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.math.BigInteger;
import java.util.Arrays;

/**
 * Tổng của nhiều số mà không có sai số cộng dồn: cộng theo thứ tự nào, chia ra cho mấy luồng rồi ghép lại, cũng được
 * đúng một kết quả. Tổng của số nguyên là đúng tuyệt đối. Tổng của số thực là số double gần tổng thật nhất, tính theo
 * thuật toán của Shewchuk (như {@code math.fsum} của Python).
 */
public final class ExactSum {
    private static final int HALF = Integer.SIZE;

    private long whole;
    /** Phần đã tràn ra khỏi {@link #whole}. */
    private BigInteger large = BigInteger.ZERO;

    private boolean real;
    /** Những số không chồng lên nhau, nhỏ đứng trước; tổng của chúng đúng bằng tổng các số thực đã cộng. */
    private double[] parts = {};

    private int size;
    /** Vô cực hoặc NaN, khi đã có số như vậy. */
    private double broken;

    public void add(Number number) {
        if (number instanceof Long exact) {
            addWhole(exact);
        } else {
            real = true;
            addReal(number.doubleValue());
        }
    }

    public void add(ExactSum other) {
        addWhole(other.whole);
        large = large.add(other.large);
        real |= other.real;
        broken += other.broken;
        for (int i = 0; i < other.size; i++) {
            addReal(other.parts[i]);
        }
    }

    private void addWhole(long number) {
        long sum = whole + number;
        if (((whole ^ sum) & (number ^ sum)) < 0) {
            large = large.add(BigInteger.valueOf(whole));
            sum = number;
        }
        whole = sum;
    }

    private void addReal(double number) {
        double x = number;
        int kept = 0;
        for (int i = 0; i < size; i++) {
            double y = parts[i];
            double sum = x + y;
            double lost = Math.abs(x) < Math.abs(y) ? x - (sum - y) : y - (sum - x);
            if (lost != 0) {
                parts[kept++] = lost;
            }
            x = sum;
        }
        if (!Double.isFinite(x)) {
            broken += x;
            size = 0;
            return;
        }
        if (kept == parts.length) {
            parts = Arrays.copyOf(parts, Math.max(4, 2 * kept));
        }
        parts[kept] = x;
        size = kept + 1;
    }

    /** Chỉ cộng số nguyên thì ra số nguyên, có một số thực là ra số thực. */
    public Number result() {
        if (real) {
            return doubleValue();
        }
        BigInteger total = large.add(BigInteger.valueOf(whole));
        if (total.bitLength() >= Long.SIZE) {
            throw bad("Kết quả vượt quá khoảng của số nguyên");
        }
        return total.longValue();
    }

    public double doubleValue() {
        if (broken != 0) {
            return broken;
        }
        ExactSum all = new ExactSum();
        for (int i = 0; i < size; i++) {
            all.addReal(parts[i]);
        }
        BigInteger total = large.add(BigInteger.valueOf(whole));
        if (total.bitLength() < Long.SIZE) {
            // Hai nửa của một số long đều đổi sang double mà không bị làm tròn.
            all.addReal((double) (total.longValue() >> HALF << HALF));
            all.addReal((double) (total.longValue() & 0xFFFFFFFFL));
        } else {
            all.addReal(total.doubleValue());
        }
        return all.broken != 0 ? all.broken : all.rounded();
    }

    /** Cộng từ số lớn xuống, dừng ở chỗ bắt đầu phải làm tròn. */
    private double rounded() {
        int rest = size - 1;
        double sum = parts[rest];
        double lost = 0;
        while (rest > 0 && lost == 0) {
            double before = sum;
            double next = parts[--rest];
            sum = before + next;
            lost = next - (sum - before);
        }
        // Phần bỏ đi nằm đúng giữa hai số double thì những số nhỏ hơn nữa quyết định làm tròn về bên nào.
        if (rest > 0 && lost != 0 && Math.signum(lost) == Math.signum(parts[rest - 1])) {
            double twice = 2 * lost;
            double other = sum + twice;
            if (other - sum == twice) {
                sum = other;
            }
        }
        return sum;
    }
}
