package de.mee02.dance.complan.model.test;

import de.mee02.dance.complan.model.StadtmobilCar;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.stream.Stream;

public class TestStadtmobilCar {
    @ParameterizedTest(name = "Type {0}: {1} -> {2}")
    @MethodSource("testCasesTypeTimeCosts")
    public void testTypeTimeCosts(StadtmobilCar.Type type,
                                  LocalDateTime from,
                                  LocalDateTime to,
                                  BigDecimal expectedCost) {
        Assertions.assertEquals(expectedCost, type.timeCosts(from, to));
    }

    private static Stream<Arguments> testCasesTypeTimeCosts() {
        return Stream.of(
                /* ===================== TYPE A ===================== */
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-02T11:00", 120),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-02T13:00", 360),
                args(StadtmobilCar.Type.A, "2026-02-03T01:00", "2026-02-03T02:00", 80),
                args(StadtmobilCar.Type.A, "2026-02-03T00:00", "2026-02-03T07:00", 560),
                args(StadtmobilCar.Type.A, "2026-02-02T06:00", "2026-02-02T08:00", 200),
                args(StadtmobilCar.Type.A, "2026-02-02T22:00", "2026-02-03T02:00", 400),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-03T10:00", 2100),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-03T12:00", 2340),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-04T10:00", 4200),
                args(StadtmobilCar.Type.A, "2026-02-06T17:00", "2026-02-09T07:00", 4200),
                args(StadtmobilCar.Type.A, "2026-02-07T10:00", "2026-02-08T10:00", 2100),
                args(StadtmobilCar.Type.A, "2026-02-06T16:30", "2026-02-06T17:30", 120),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-09T10:00", 11600),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-10T10:00", 13700),
                args(StadtmobilCar.Type.A, "2026-02-05T15:00", "2026-02-09T10:00", 6900),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-02T10:30", 120),
                args(StadtmobilCar.Type.A, "2026-02-02T06:30", "2026-02-02T07:30", 100),
                args(StadtmobilCar.Type.A, "2026-02-02T06:45", "2026-02-02T07:45", 110),
                args(StadtmobilCar.Type.A, "2026-02-02T06:46", "2026-02-02T07:46", 230),
                args(StadtmobilCar.Type.A, "2026-02-02T23:30", "2026-02-03T00:30", 100),
                args(StadtmobilCar.Type.A, "2026-02-02T07:01", "2026-02-02T08:01", 240),
                args(StadtmobilCar.Type.A, "2026-02-02T05:00", "2026-02-02T09:30", 520),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-02T20:00", 1200),
                args(StadtmobilCar.Type.A, "2026-02-02T10:00", "2026-02-02T23:00", 1560),

                /* ===================== TYPE B ===================== */
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-02T11:00", 150),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-02T13:00", 450),
                args(StadtmobilCar.Type.B, "2026-02-03T01:00", "2026-02-03T02:00", 80),
                args(StadtmobilCar.Type.B, "2026-02-03T00:00", "2026-02-03T07:00", 560),
                args(StadtmobilCar.Type.B, "2026-02-02T06:00", "2026-02-02T08:00", 230),
                args(StadtmobilCar.Type.B, "2026-02-02T22:00", "2026-02-03T02:00", 460),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-03T10:00", 2300),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-03T12:00", 2600),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-04T10:00", 4600),
                args(StadtmobilCar.Type.B, "2026-02-06T17:00", "2026-02-09T07:00", 4600),
                args(StadtmobilCar.Type.B, "2026-02-07T10:00", "2026-02-08T10:00", 2300),
                args(StadtmobilCar.Type.B, "2026-02-06T16:30", "2026-02-06T17:30", 150),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-09T10:00", 12600),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-10T10:00", 14900),
                args(StadtmobilCar.Type.B, "2026-02-05T15:00", "2026-02-09T10:00", 7650),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-02T10:30", 150),
                args(StadtmobilCar.Type.B, "2026-02-02T06:30", "2026-02-02T07:30", 115),
                args(StadtmobilCar.Type.B, "2026-02-02T06:45", "2026-02-02T07:45", 133),
                args(StadtmobilCar.Type.B, "2026-02-02T06:46", "2026-02-02T07:46", 283),
                args(StadtmobilCar.Type.B, "2026-02-02T23:30", "2026-02-03T00:30", 115),
                args(StadtmobilCar.Type.B, "2026-02-02T07:01", "2026-02-02T08:01", 300),
                args(StadtmobilCar.Type.B, "2026-02-02T05:00", "2026-02-02T09:30", 610),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-02T20:00", 1500),
                args(StadtmobilCar.Type.B, "2026-02-02T10:00", "2026-02-02T23:00", 1950),

                /* ===================== TYPE C ===================== */
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-02T11:00", 180),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-02T13:00", 540),
                args(StadtmobilCar.Type.C, "2026-02-03T01:00", "2026-02-03T02:00", 80),
                args(StadtmobilCar.Type.C, "2026-02-03T00:00", "2026-02-03T07:00", 560),
                args(StadtmobilCar.Type.C, "2026-02-02T06:00", "2026-02-02T08:00", 260),
                args(StadtmobilCar.Type.C, "2026-02-02T22:00", "2026-02-03T02:00", 520),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-03T10:00", 2500),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-03T12:00", 2860),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-04T10:00", 5000),
                args(StadtmobilCar.Type.C, "2026-02-06T17:00", "2026-02-09T07:00", 5000),
                args(StadtmobilCar.Type.C, "2026-02-07T10:00", "2026-02-08T10:00", 2500),
                args(StadtmobilCar.Type.C, "2026-02-06T16:30", "2026-02-06T17:30", 180),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-09T10:00", 13600),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-10T10:00", 16100),
                args(StadtmobilCar.Type.C, "2026-02-05T15:00", "2026-02-09T10:00", 8400),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-02T10:30", 180),
                args(StadtmobilCar.Type.C, "2026-02-02T06:30", "2026-02-02T07:30", 130),
                args(StadtmobilCar.Type.C, "2026-02-02T06:45", "2026-02-02T07:45", 155),
                args(StadtmobilCar.Type.C, "2026-02-02T06:46", "2026-02-02T07:46", 335),
                args(StadtmobilCar.Type.C, "2026-02-02T23:30", "2026-02-03T00:30", 130),
                args(StadtmobilCar.Type.C, "2026-02-02T07:01", "2026-02-02T08:01", 360),
                args(StadtmobilCar.Type.C, "2026-02-02T05:00", "2026-02-02T09:30", 700),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-02T20:00", 1800),
                args(StadtmobilCar.Type.C, "2026-02-02T10:00", "2026-02-02T23:00", 2340),

                /* ===================== TYPE D ===================== */
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-02T11:00", 220),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-02T13:00", 660),
                args(StadtmobilCar.Type.D, "2026-02-03T01:00", "2026-02-03T02:00", 80),
                args(StadtmobilCar.Type.D, "2026-02-03T00:00", "2026-02-03T07:00", 560),
                args(StadtmobilCar.Type.D, "2026-02-02T06:00", "2026-02-02T08:00", 300),
                args(StadtmobilCar.Type.D, "2026-02-02T22:00", "2026-02-03T02:00", 600),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-03T10:00", 2800),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-03T12:00", 3240),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-04T10:00", 5600),
                args(StadtmobilCar.Type.D, "2026-02-06T17:00", "2026-02-09T07:00", 5600),
                args(StadtmobilCar.Type.D, "2026-02-07T10:00", "2026-02-08T10:00", 2800),
                args(StadtmobilCar.Type.D, "2026-02-06T16:30", "2026-02-06T17:30", 220),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-09T10:00", 14600),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-10T10:00", 17400),
                args(StadtmobilCar.Type.D, "2026-02-05T15:00", "2026-02-09T10:00", 9500),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-02T10:30", 220),
                args(StadtmobilCar.Type.D, "2026-02-02T06:30", "2026-02-02T07:30", 150),
                args(StadtmobilCar.Type.D, "2026-02-02T06:45", "2026-02-02T07:45", 185),
                args(StadtmobilCar.Type.D, "2026-02-02T06:46", "2026-02-02T07:46", 405),
                args(StadtmobilCar.Type.D, "2026-02-02T23:30", "2026-02-03T00:30", 150),
                args(StadtmobilCar.Type.D, "2026-02-02T07:01", "2026-02-02T08:01", 440),
                args(StadtmobilCar.Type.D, "2026-02-02T05:00", "2026-02-02T09:30", 820),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-02T20:00", 2200),
                args(StadtmobilCar.Type.D, "2026-02-02T10:00", "2026-02-02T23:00", 2800),

                /* ===================== TYPE E ===================== */
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-02T11:00", 240),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-02T13:00", 720),
                args(StadtmobilCar.Type.E, "2026-02-03T01:00", "2026-02-03T02:00", 80),
                args(StadtmobilCar.Type.E, "2026-02-03T00:00", "2026-02-03T07:00", 560),
                args(StadtmobilCar.Type.E, "2026-02-02T06:00", "2026-02-02T08:00", 320),
                args(StadtmobilCar.Type.E, "2026-02-02T22:00", "2026-02-03T02:00", 640),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-03T10:00", 3000),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-03T12:00", 3480),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-04T10:00", 6000),
                args(StadtmobilCar.Type.E, "2026-02-06T17:00", "2026-02-09T07:00", 6000),
                args(StadtmobilCar.Type.E, "2026-02-07T10:00", "2026-02-08T10:00", 3000),
                args(StadtmobilCar.Type.E, "2026-02-06T16:30", "2026-02-06T17:30", 240),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-09T10:00", 15600),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-10T10:00", 18600),
                args(StadtmobilCar.Type.E, "2026-02-05T15:00", "2026-02-09T10:00", 10200),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-02T10:30", 240),
                args(StadtmobilCar.Type.E, "2026-02-02T06:30", "2026-02-02T07:30", 160),
                args(StadtmobilCar.Type.E, "2026-02-02T06:45", "2026-02-02T07:45", 200),
                args(StadtmobilCar.Type.E, "2026-02-02T06:46", "2026-02-02T07:46", 440),
                args(StadtmobilCar.Type.E, "2026-02-02T23:30", "2026-02-03T00:30", 160),
                args(StadtmobilCar.Type.E, "2026-02-02T07:01", "2026-02-02T08:01", 480),
                args(StadtmobilCar.Type.E, "2026-02-02T05:00", "2026-02-02T09:30", 880),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-02T20:00", 2400),
                args(StadtmobilCar.Type.E, "2026-02-02T10:00", "2026-02-02T23:00", 3000),

                /* ===================== TYPE F ===================== */
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-02T11:00", 280),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-02T13:00", 840),
                args(StadtmobilCar.Type.F, "2026-02-03T01:00", "2026-02-03T02:00", 80),
                args(StadtmobilCar.Type.F, "2026-02-03T00:00", "2026-02-03T07:00", 560),
                args(StadtmobilCar.Type.F, "2026-02-02T06:00", "2026-02-02T08:00", 360),
                args(StadtmobilCar.Type.F, "2026-02-02T22:00", "2026-02-03T02:00", 720),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-03T10:00", 3500),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-03T12:00", 4060),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-04T10:00", 7000),
                args(StadtmobilCar.Type.F, "2026-02-06T17:00", "2026-02-09T07:00", 7000),
                args(StadtmobilCar.Type.F, "2026-02-07T10:00", "2026-02-08T10:00", 3500),
                args(StadtmobilCar.Type.F, "2026-02-06T16:30", "2026-02-06T17:30", 280),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-09T10:00", 17600),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-10T10:00", 21100),
                args(StadtmobilCar.Type.F, "2026-02-05T15:00", "2026-02-09T10:00", 11900),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-02T10:30", 280),
                args(StadtmobilCar.Type.F, "2026-02-02T06:30", "2026-02-02T07:30", 180),
                args(StadtmobilCar.Type.F, "2026-02-02T06:45", "2026-02-02T07:45", 230),
                args(StadtmobilCar.Type.F, "2026-02-02T06:46", "2026-02-02T07:46", 510),
                args(StadtmobilCar.Type.F, "2026-02-02T23:30", "2026-02-03T00:30", 180),
                args(StadtmobilCar.Type.F, "2026-02-02T07:01", "2026-02-02T08:01", 560),
                args(StadtmobilCar.Type.F, "2026-02-02T05:00", "2026-02-02T09:30", 1000),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-02T20:00", 2800),
                args(StadtmobilCar.Type.F, "2026-02-02T10:00", "2026-02-02T23:00", 3500),

                /* ===================== TYPE G ===================== */
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-02T11:00", 380),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-02T13:00", 1140),
                args(StadtmobilCar.Type.G, "2026-02-03T01:00", "2026-02-03T02:00", 80),
                args(StadtmobilCar.Type.G, "2026-02-03T00:00", "2026-02-03T07:00", 560),
                args(StadtmobilCar.Type.G, "2026-02-02T06:00", "2026-02-02T08:00", 460),
                args(StadtmobilCar.Type.G, "2026-02-02T22:00", "2026-02-03T02:00", 920),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-03T10:00", 4400),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-03T12:00", 5160),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-04T10:00", 8800),
                args(StadtmobilCar.Type.G, "2026-02-06T17:00", "2026-02-09T07:00", 8800),
                args(StadtmobilCar.Type.G, "2026-02-07T10:00", "2026-02-08T10:00", 4400),
                args(StadtmobilCar.Type.G, "2026-02-06T16:30", "2026-02-06T17:30", 380),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-09T10:00", 21600),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-10T10:00", 26000),
                args(StadtmobilCar.Type.G, "2026-02-05T15:00", "2026-02-09T10:00", 15100),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-02T10:30", 380),
                args(StadtmobilCar.Type.G, "2026-02-02T06:30", "2026-02-02T07:30", 230),
                args(StadtmobilCar.Type.G, "2026-02-02T06:45", "2026-02-02T07:45", 305),
                args(StadtmobilCar.Type.G, "2026-02-02T06:46", "2026-02-02T07:46", 685),
                args(StadtmobilCar.Type.G, "2026-02-02T23:30", "2026-02-03T00:30", 230),
                args(StadtmobilCar.Type.G, "2026-02-02T07:01", "2026-02-02T08:01", 760),
                args(StadtmobilCar.Type.G, "2026-02-02T05:00", "2026-02-02T09:30", 1300),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-02T20:00", 3800),
                args(StadtmobilCar.Type.G, "2026-02-02T10:00", "2026-02-02T23:00", 4400),

                /* ===================== TYPE H ===================== */
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-02T11:00", 480),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-02T13:00", 1440),
                args(StadtmobilCar.Type.H, "2026-02-03T01:00", "2026-02-03T02:00", 80),
                args(StadtmobilCar.Type.H, "2026-02-03T00:00", "2026-02-03T07:00", 560),
                args(StadtmobilCar.Type.H, "2026-02-02T06:00", "2026-02-02T08:00", 560),
                args(StadtmobilCar.Type.H, "2026-02-02T22:00", "2026-02-03T02:00", 1120),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-03T10:00", 4900),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-03T12:00", 5860),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-04T10:00", 9800),
                args(StadtmobilCar.Type.H, "2026-02-06T17:00", "2026-02-09T07:00", 9800),
                args(StadtmobilCar.Type.H, "2026-02-07T10:00", "2026-02-08T10:00", 4900),
                args(StadtmobilCar.Type.H, "2026-02-06T16:30", "2026-02-06T17:30", 480),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-09T10:00", 24600),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-10T10:00", 29500),
                args(StadtmobilCar.Type.H, "2026-02-05T15:00", "2026-02-09T10:00", 17100),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-02T10:30", 480),
                args(StadtmobilCar.Type.H, "2026-02-02T06:30", "2026-02-02T07:30", 280),
                args(StadtmobilCar.Type.H, "2026-02-02T06:45", "2026-02-02T07:45", 380),
                args(StadtmobilCar.Type.H, "2026-02-02T06:46", "2026-02-02T07:46", 860),
                args(StadtmobilCar.Type.H, "2026-02-02T23:30", "2026-02-03T00:30", 280),
                args(StadtmobilCar.Type.H, "2026-02-02T07:01", "2026-02-02T08:01", 960),
                args(StadtmobilCar.Type.H, "2026-02-02T05:00", "2026-02-02T09:30", 1600),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-02T20:00", 4800),
                args(StadtmobilCar.Type.H, "2026-02-02T10:00", "2026-02-02T23:00", 4900)
        );
    }

    @ParameterizedTest(name = "Type {0}: {1} km -> {2}")
    @MethodSource("testCasesTypeDistanceCosts")
    public void testTypeDistanceCosts(StadtmobilCar.Type type, int kilometers, BigDecimal expectedCost) {
        Assertions.assertEquals(expectedCost, type.distanceCosts(BigInteger.valueOf(kilometers)).setScale(2));
    }

    private static Stream<Arguments> testCasesTypeDistanceCosts() {
        return Stream.of(
                Arguments.of(StadtmobilCar.Type.A, 1, BigDecimal.valueOf(25, 2)),
                Arguments.of(StadtmobilCar.Type.A, 50, BigDecimal.valueOf(1250, 2)),
                Arguments.of(StadtmobilCar.Type.A, 99, BigDecimal.valueOf(2475, 2)),
                Arguments.of(StadtmobilCar.Type.A, 100, BigDecimal.valueOf(2500, 2)),
                Arguments.of(StadtmobilCar.Type.A, 101, BigDecimal.valueOf(2519, 2)),
                Arguments.of(StadtmobilCar.Type.A, 150, BigDecimal.valueOf(3450, 2)),
                Arguments.of(StadtmobilCar.Type.A, 200, BigDecimal.valueOf(4400, 2)),
                Arguments.of(StadtmobilCar.Type.B, 1, BigDecimal.valueOf(25, 2)),
                Arguments.of(StadtmobilCar.Type.B, 50, BigDecimal.valueOf(1250, 2)),
                Arguments.of(StadtmobilCar.Type.B, 99, BigDecimal.valueOf(2475, 2)),
                Arguments.of(StadtmobilCar.Type.B, 100, BigDecimal.valueOf(2500, 2)),
                Arguments.of(StadtmobilCar.Type.B, 101, BigDecimal.valueOf(2519, 2)),
                Arguments.of(StadtmobilCar.Type.B, 150, BigDecimal.valueOf(3450, 2)),
                Arguments.of(StadtmobilCar.Type.B, 200, BigDecimal.valueOf(4400, 2)),
                Arguments.of(StadtmobilCar.Type.C, 1, BigDecimal.valueOf(27, 2)),
                Arguments.of(StadtmobilCar.Type.C, 50, BigDecimal.valueOf(1350, 2)),
                Arguments.of(StadtmobilCar.Type.C, 99, BigDecimal.valueOf(2673, 2)),
                Arguments.of(StadtmobilCar.Type.C, 100, BigDecimal.valueOf(2700, 2)),
                Arguments.of(StadtmobilCar.Type.C, 101, BigDecimal.valueOf(2721, 2)),
                Arguments.of(StadtmobilCar.Type.C, 150, BigDecimal.valueOf(3750, 2)),
                Arguments.of(StadtmobilCar.Type.C, 200, BigDecimal.valueOf(4800, 2)),
                Arguments.of(StadtmobilCar.Type.D, 1, BigDecimal.valueOf(29, 2)),
                Arguments.of(StadtmobilCar.Type.D, 50, BigDecimal.valueOf(1450, 2)),
                Arguments.of(StadtmobilCar.Type.D, 99, BigDecimal.valueOf(2871, 2)),
                Arguments.of(StadtmobilCar.Type.D, 100, BigDecimal.valueOf(2900, 2)),
                Arguments.of(StadtmobilCar.Type.D, 101, BigDecimal.valueOf(2923, 2)),
                Arguments.of(StadtmobilCar.Type.D, 150, BigDecimal.valueOf(4050, 2)),
                Arguments.of(StadtmobilCar.Type.D, 200, BigDecimal.valueOf(5200, 2)),
                Arguments.of(StadtmobilCar.Type.E, 1, BigDecimal.valueOf(30, 2)),
                Arguments.of(StadtmobilCar.Type.E, 50, BigDecimal.valueOf(1500, 2)),
                Arguments.of(StadtmobilCar.Type.E, 99, BigDecimal.valueOf(2970, 2)),
                Arguments.of(StadtmobilCar.Type.E, 100, BigDecimal.valueOf(3000, 2)),
                Arguments.of(StadtmobilCar.Type.E, 101, BigDecimal.valueOf(3024, 2)),
                Arguments.of(StadtmobilCar.Type.E, 150, BigDecimal.valueOf(4200, 2)),
                Arguments.of(StadtmobilCar.Type.E, 200, BigDecimal.valueOf(5400, 2)),
                Arguments.of(StadtmobilCar.Type.F, 1, BigDecimal.valueOf(32, 2)),
                Arguments.of(StadtmobilCar.Type.F, 50, BigDecimal.valueOf(1600, 2)),
                Arguments.of(StadtmobilCar.Type.F, 99, BigDecimal.valueOf(3168, 2)),
                Arguments.of(StadtmobilCar.Type.F, 100, BigDecimal.valueOf(3200, 2)),
                Arguments.of(StadtmobilCar.Type.F, 101, BigDecimal.valueOf(3226, 2)),
                Arguments.of(StadtmobilCar.Type.F, 150, BigDecimal.valueOf(4500, 2)),
                Arguments.of(StadtmobilCar.Type.F, 200, BigDecimal.valueOf(5800, 2)),
                Arguments.of(StadtmobilCar.Type.G, 1, BigDecimal.valueOf(36, 2)),
                Arguments.of(StadtmobilCar.Type.G, 50, BigDecimal.valueOf(1800, 2)),
                Arguments.of(StadtmobilCar.Type.G, 99, BigDecimal.valueOf(3564, 2)),
                Arguments.of(StadtmobilCar.Type.G, 100, BigDecimal.valueOf(3600, 2)),
                Arguments.of(StadtmobilCar.Type.G, 101, BigDecimal.valueOf(3630, 2)),
                Arguments.of(StadtmobilCar.Type.G, 150, BigDecimal.valueOf(5100, 2)),
                Arguments.of(StadtmobilCar.Type.G, 200, BigDecimal.valueOf(6600, 2)),
                Arguments.of(StadtmobilCar.Type.H, 1, BigDecimal.valueOf(38, 2)),
                Arguments.of(StadtmobilCar.Type.H, 50, BigDecimal.valueOf(1900, 2)),
                Arguments.of(StadtmobilCar.Type.H, 99, BigDecimal.valueOf(3762, 2)),
                Arguments.of(StadtmobilCar.Type.H, 100, BigDecimal.valueOf(3800, 2)),
                Arguments.of(StadtmobilCar.Type.H, 101, BigDecimal.valueOf(3832, 2)),
                Arguments.of(StadtmobilCar.Type.H, 150, BigDecimal.valueOf(5400, 2)),
                Arguments.of(StadtmobilCar.Type.H, 200, BigDecimal.valueOf(7000, 2))
        );
    }

    // Electric cars pay 3 ct/km less; values from the Tarif- und Gebührenordnung (valid from 01.01.2027)
    @ParameterizedTest(name = "Type {0} electric: {1} km -> {2}")
    @MethodSource("testCasesTypeElectricDistanceCosts")
    public void testTypeElectricDistanceCosts(StadtmobilCar.Type type, int kilometers, BigDecimal expectedCost) {
        Assertions.assertEquals(expectedCost,
                type.distanceCosts(BigInteger.valueOf(kilometers), true).setScale(2));
    }

    private static Stream<Arguments> testCasesTypeElectricDistanceCosts() {
        return Stream.of(
                Arguments.of(StadtmobilCar.Type.A, 150, BigDecimal.valueOf(3000, 2)),
                Arguments.of(StadtmobilCar.Type.D, 50, BigDecimal.valueOf(1300, 2)),
                Arguments.of(StadtmobilCar.Type.G, 150, BigDecimal.valueOf(4650, 2)),
                Arguments.of(StadtmobilCar.Type.H, 101, BigDecimal.valueOf(3529, 2))
        );
    }

    @Test
    public void testElectricFlagIsPartOfIdentity() {
        StadtmobilCar combustion = new StadtmobilCar(5, StadtmobilCar.Type.D, "A");
        StadtmobilCar electric = StadtmobilCar.electric(5, StadtmobilCar.Type.D, "A");
        Assertions.assertNotEquals(combustion, electric);
        Assertions.assertTrue(electric.electric());
        Assertions.assertTrue(electric.drivenBy(null).electric());
    }

    private static Arguments args(StadtmobilCar.Type type, String from, String to, int expectedCost) {
        return Arguments.of(
                type,
                LocalDateTime.parse(from),
                LocalDateTime.parse(to),
                BigDecimal.valueOf(expectedCost, 2)
        );
    }
}
