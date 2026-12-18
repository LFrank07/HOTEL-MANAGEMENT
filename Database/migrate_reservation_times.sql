-- One-time migration for an existing database created with the original schema.
-- Back up the database first. Old DATE values become midnight; review and adjust
-- planned times (especially existing unassigned bookings) before using the app.
USE Hotel_Management_Group3;
ALTER TABLE Reservation DROP CHECK CHK_Reservation_Dates;
ALTER TABLE Reservation
    MODIFY StartDate DATETIME NOT NULL,
    MODIFY EndDate DATETIME NOT NULL,
    ADD COLUMN Room_Number VARCHAR(10) NULL AFTER EndDate,
    ADD CONSTRAINT FK_Reservation_Room FOREIGN KEY (Hotel_ID, Room_Number)
        REFERENCES Room (Hotel_ID, Room_Number) ON DELETE RESTRICT ON UPDATE CASCADE,
    ADD CONSTRAINT CHK_Reservation_Dates CHECK (EndDate >= StartDate);
UPDATE Reservation r JOIN Stays s ON s.Reservation_ID = r.Reservation_ID
SET r.Room_Number = s.Room_Number;
-- Old pending/confirmed reservations without a stay have no known room.
-- Assign/rebook these manually; they cannot protect a particular room until assigned.
