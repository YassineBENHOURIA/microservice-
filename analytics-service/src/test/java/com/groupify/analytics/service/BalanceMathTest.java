package com.groupify.analytics.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.groupify.analytics.service.BalanceMath.Member;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BalanceMathTest {

    private static Member m(String id, double gpa, int p, int d, int w, int pm, int ps, Integer cluster) {
        return new Member(id, gpa, Map.of("PROGRAMMING", p, "DESIGN", d, "WRITING", w, "PROJECT_MANAGEMENT", pm, "PUBLIC_SPEAKING", ps), cluster);
    }

    @Test
    void groupStats() {
        List<Member> g1 = List.of(m("a", 10, 5, 1, 1, 1, 1, 0), m("b", 14, 1, 5, 1, 1, 1, 1));
        List<Member> g2 = List.of(m("c", 12, 4, 4, 4, 4, 4, 2), m("d", 12, 1, 1, 1, 1, 1, 2));
        assertEquals(12.0, BalanceMath.group(g1, 4).avgGpa());
        assertEquals(40, BalanceMath.group(g1, 4).skillCoverage());   // 2 compétences sur 5
        assertEquals(100, BalanceMath.group(g2, 4).skillCoverage());  // 5 sur 5
        assertEquals(1.0, BalanceMath.group(g1, 4).diversity());      // 2 profils / min(4, 2)
        assertEquals(0.5, BalanceMath.group(g2, 4).diversity());      // 1 profil / 2
    }

    @Test
    void overall() {
        List<Member> g1 = List.of(m("a", 10, 5, 1, 1, 1, 1, 0), m("b", 14, 1, 5, 1, 1, 1, 1));
        List<Member> g2 = List.of(m("c", 12, 4, 4, 4, 4, 4, 2), m("d", 12, 1, 1, 1, 1, 1, 2));
        BalanceMath.Overall o = BalanceMath.overall(List.of(g1, g2), 4);
        assertEquals(0.0, o.gpaStdDev());          // moyennes égales (12 et 12)
        assertEquals(70, o.skillCoverage());
        assertEquals(0.75, o.diversityIndex());
    }

    @Test
    void separatedGroupsHaveHigherStdDev() {
        List<List<Member>> h = List.of(
                List.of(m("a", 10, 0, 0, 0, 0, 0, 0), m("b", 10, 0, 0, 0, 0, 0, 0)),
                List.of(m("c", 16, 0, 0, 0, 0, 0, 1), m("d", 16, 0, 0, 0, 0, 0, 1)));
        assertEquals(3.0, BalanceMath.overall(h, 4).gpaStdDev());
    }

    @Test
    void emptyInputsAreSafe() {
        assertEquals(0.0, BalanceMath.overall(List.of(), 4).gpaStdDev());
        assertEquals(0.0, BalanceMath.group(List.of(), 4).avgGpa());
        assertEquals(0.0, BalanceMath.randomBaselineStdDev(List.of(), 7));
    }
}
