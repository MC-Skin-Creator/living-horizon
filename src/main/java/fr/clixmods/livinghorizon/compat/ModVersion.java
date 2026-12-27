package fr.clixmods.livinghorizon.compat;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The number of a mod's version, as far as it can be compared: {@code 0.2.21} of {@code 0.2.21-beta}.
 * What follows the numbers is left out, since mods write it each their own way.
 */
public final class ModVersion implements Comparable<ModVersion> {
    private static final Pattern NUMBERS = Pattern.compile("v?(\\d{1,9}(?:\\.\\d{1,9})*)(?!\\d).*", Pattern.DOTALL);

    private final int[] numbers;

    private ModVersion(int[] numbers) {
        this.numbers = numbers;
    }

    /** Null where the text does not start with a number, or there is none: a loader that does not say it. */
    public static @Nullable ModVersion parse(@Nullable String text) {
        Matcher matcher = NUMBERS.matcher(text == null ? "" : text.strip());
        if (!matcher.matches()) return null;
        return new ModVersion(Arrays.stream(matcher.group(1).split("\\.")).mapToInt(Integer::parseInt).toArray());
    }

    /** A version written in the code: one that cannot be read is a mistake there. */
    static ModVersion of(String text) {
        ModVersion version = parse(text);
        if (version == null) throw new IllegalArgumentException("not a version: " + text);
        return version;
    }

    /** Numbers one by one, a missing one as 0: 3.5 is 3.5.0. */
    @Override
    public int compareTo(ModVersion other) {
        for (int i = 0; i < Math.max(numbers.length, other.numbers.length); i++) {
            int mine = i < numbers.length ? numbers[i] : 0, its = i < other.numbers.length ? other.numbers[i] : 0;
            if (mine != its) return Integer.compare(mine, its);
        }
        return 0;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ModVersion version && compareTo(version) == 0;
    }

    @Override
    public int hashCode() {
        int length = numbers.length;
        while (length > 0 && numbers[length - 1] == 0) length--;
        return Arrays.hashCode(Arrays.copyOf(numbers, length));
    }

    @Override
    public String toString() {
        return Arrays.stream(numbers).mapToObj(Integer::toString).collect(Collectors.joining("."));
    }
}
