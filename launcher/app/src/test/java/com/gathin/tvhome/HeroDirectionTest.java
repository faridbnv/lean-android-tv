package com.gathin.tvhome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The first letter with a direction decides the hero's alignment and whether Latin tracking applies. */
public class HeroDirectionTest {
    @Test public void persianTitlesAreRightToLeftEvenWithLatinOrDigitsInside() {
        assertTrue(ForYouHero.startsRightToLeft("یک، دو و سه؛ چهار عدد"));
        assertTrue(ForYouHero.startsRightToLeft("بخش اول : حل 12 مسئله (Example)"));
        assertTrue(ForYouHero.startsRightToLeft("12 مسئله"));   // digits are neutral: the first letter decides
    }

    @Test public void latinTitlesAreLeftToRight() {
        assertFalse(ForYouHero.startsRightToLeft("An Ordinary Title"));
        assertFalse(ForYouHero.startsRightToLeft("Example و یک نمونه"));
        assertFalse(ForYouHero.startsRightToLeft(""));
        assertFalse(ForYouHero.startsRightToLeft("2026"));
    }
}
