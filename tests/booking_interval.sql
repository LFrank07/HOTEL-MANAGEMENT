-- MySQL 8: every result should have passed = 1.
-- The same half-open comparison used by room search and booking.
SELECT 'checkout 08:00, next check-in 12:00' AS scenario,
       NOT ('2026-12-14 07:00:00' < '2026-12-14 18:00:00'
            AND '2026-12-14 08:00:00' > '2026-12-14 12:00:00') AS passed
UNION ALL
SELECT 'checkout and next check-in at 08:00',
       NOT ('2026-12-14 07:00:00' < '2026-12-14 18:00:00'
            AND '2026-12-14 08:00:00' > '2026-12-14 08:00:00')
UNION ALL
SELECT 'overlap at 07:59',
       ('2026-12-14 07:00:00' < '2026-12-14 18:00:00'
        AND '2026-12-14 08:00:00' > '2026-12-14 07:59:00');
