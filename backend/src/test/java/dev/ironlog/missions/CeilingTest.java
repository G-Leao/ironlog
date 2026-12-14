package dev.ironlog.missions;

import static dev.ironlog.progression.Difficulty.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CeilingTest {
    @Test void tetoCresceComOHistorico() {
        assertEquals(HARD, Ceiling.of(3, 50));
        assertEquals(ELITE, Ceiling.of(30, 6));
        assertEquals(EXTREME, Ceiling.of(30, 12));
        assertEquals(HARD, Ceiling.apply(EXTREME, HARD));
        assertEquals(EASY, Ceiling.apply(EASY, HARD));
    }
}
