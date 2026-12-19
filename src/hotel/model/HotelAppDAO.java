package hotel.model;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.sql.Timestamp;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HotelAppDAO {

    public static class RoomOption {
        public final int hotelId;
        public final String hotelName;
        public final String roomNumber;
        public final int floorNumber;
        public final int typeId;
        public final String roomTypeName;
        public final int capacity;
        public final BigDecimal effectivePrice;
        public final String roomStatus;

        public RoomOption(int hotelId, String hotelName, String roomNumber, int floorNumber,
                          int typeId, String roomTypeName, int capacity,
                          BigDecimal effectivePrice, String roomStatus) {
            this.hotelId = hotelId;
            this.hotelName = hotelName;
            this.roomNumber = roomNumber;
            this.floorNumber = floorNumber;
            this.typeId = typeId;
            this.roomTypeName = roomTypeName;
            this.capacity = capacity;
            this.effectivePrice = effectivePrice;
            this.roomStatus = roomStatus;
        }
    }

    public static class GuestSummary {
        public final int guestId;
        public final String docId;
        public final String name;
        public final String phone;
        public final String stayStatus;
        public final String paymentStatus;

        public GuestSummary(int guestId, String docId, String name, String phone) {
            this(guestId, docId, name, phone, "No Stay", "N/A");
        }

        public GuestSummary(int guestId, String docId, String name, String phone,
                            String stayStatus, String paymentStatus) {
            this.guestId = guestId;
            this.docId = docId;
            this.name = name;
            this.phone = phone;
            this.stayStatus = stayStatus;
            this.paymentStatus = paymentStatus;
        }
    }

    public static class CheckoutAlertRoom {
        public final int hotelId;
        public final String hotelName;
        public final String roomNumber;
        public final int stayId;
        public final int reservationId;
        public final String guestName;
        public final Date checkInDate;
        public final Date expectedEndDate;
        public final String alertStatus;

        public CheckoutAlertRoom(int hotelId, String hotelName, String roomNumber, int stayId,
                                 int reservationId, String guestName, Date checkInDate,
                                 Date expectedEndDate, String alertStatus) {
            this.hotelId = hotelId;
            this.hotelName = hotelName;
            this.roomNumber = roomNumber;
            this.stayId = stayId;
            this.reservationId = reservationId;
            this.guestName = guestName;
            this.checkInDate = checkInDate;
            this.expectedEndDate = expectedEndDate;
            this.alertStatus = alertStatus;
        }
    }

    public static String formatDotMoney(BigDecimal amount) {
        if (amount == null) return "0";
        BigDecimal normalized = amount.stripTrailingZeros();
        if (normalized.scale() < 0) {
            normalized = normalized.setScale(0);
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0.##", symbols);
        return df.format(normalized);
    }

    public static BigDecimal parseDotMoney(String raw) {
        if (raw == null) return null;
        String cleaned = raw.trim().replace(".", "").replace(" ", "").replace(",", ".");
        if (cleaned.isEmpty()) return null;
        return new BigDecimal(cleaned);
    }

    public static String friendlyDbMessage(Exception ex) {
        if (ex == null) {
            return "Something went wrong while processing your request. Please try again.";
        }
        String raw = ex.getMessage() != null ? ex.getMessage().trim() : "";
        String lower = raw.toLowerCase(Locale.ROOT);
        if (lower.contains("uq_stays_reservation") || lower.contains("duplicate entry")) {
            return "This reservation has already been checked in and cannot be checked in again.";
        }
        if (lower.contains("foreign key constraint fails") || lower.contains("on delete restrict")) {
            return "Cannot delete or change this item because it is still linked to existing bookings, stays, rooms, or staff.";
        }
        if (lower.contains("invoice already paid")) {
            return "This invoice has already been paid in full.";
        }
        if (lower.contains("already belongs to another guest") || lower.contains("already used by another guest")) {
            return raw;
        }
        if (raw.isEmpty()) {
            return "Something went wrong while processing your request. Please try again.";
        }
        return raw;
    }

    private int nextId(Connection conn, String table, String idColumn) throws SQLException {
        String sql = "SELECT COALESCE(MAX(" + idColumn + "), 0) + 1 FROM " + table;
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        return 1;
    }

    public Map<Integer, String> getHotels() throws SQLException {
        Map<Integer, String> map = new LinkedHashMap<>();
        String sql = "SELECT Hotel_ID, Name, Address FROM Hotels ORDER BY Hotel_ID";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int id = rs.getInt("Hotel_ID");
                String name = rs.getString("Name") != null ? rs.getString("Name").trim() : "";
                String addr = rs.getString("Address") != null ? rs.getString("Address").trim() : "";
                map.put(id, id + " - " + name + (addr.isEmpty() ? "" : " (" + addr + ")"));
            }
        }
        return map;
    }

    public void ensureDefaultRoomTypes() throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM RoomType")) {
            if (rs.next() && rs.getInt(1) == 0) {
                String sql = "INSERT INTO RoomType (TypeID, Name, BasePrice, Capacity) VALUES " +
                        "(1, 'Standard Single', 500000.00, 1), " +
                        "(2, 'Standard Double', 800000.00, 2), " +
                        "(3, 'Superior Twin', 1100000.00, 2), " +
                        "(4, 'Deluxe Family', 1600000.00, 4), " +
                        "(5, 'Executive Suite', 2500000.00, 5)";
                st.executeUpdate(sql);
            }
        }
    }

    public Map<Integer, String> getRoomTypes() throws SQLException {
        ensureDefaultRoomTypes();
        Map<Integer, String> map = new LinkedHashMap<>();
        String sql = "SELECT TypeID, Name, Capacity, BasePrice FROM RoomType ORDER BY TypeID";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int id = rs.getInt("TypeID");
                String name = rs.getString("Name") != null ? rs.getString("Name").trim() : "";
                int cap = rs.getInt("Capacity");
                BigDecimal price = rs.getBigDecimal("BasePrice");
                map.put(id, name + " (Max " + cap + " | " + formatDotMoney(price) + ")");
            }
        }
        return map;
    }

    public List<String> getRoomTypeNames() throws SQLException {
        ensureDefaultRoomTypes();
        List<String> names = new ArrayList<>();
        String sql = "SELECT Name FROM RoomType GROUP BY Name ORDER BY MIN(TypeID)";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                String name = rs.getString("Name");
                if (name != null && !name.trim().isEmpty()) {
                    names.add(name.trim());
                }
            }
        }
        return names;
    }

    public int addRoomType(String name, BigDecimal basePrice, int capacity) throws SQLException {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter a room type name.");
        }
        if (capacity < 1 || capacity > 5) {
            throw new IllegalArgumentException("Guest capacity must be between 1 and 5.");
        }
        if (basePrice == null || basePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Default price cannot be negative.");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            int nextId = nextId(conn, "RoomType", "TypeID");
            String sql = "INSERT INTO RoomType (TypeID, Name, BasePrice, Capacity) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, nextId);
                ps.setString(2, name.trim());
                ps.setBigDecimal(3, basePrice);
                ps.setInt(4, capacity);
                ps.executeUpdate();
                return nextId;
            }
        }
    }

    public int addHotel(String name, String address) throws SQLException {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter a hotel name.");
        }
        if (address == null || address.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter a hotel address.");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            int nextId = nextId(conn, "Hotels", "Hotel_ID");
            String sql = "INSERT INTO Hotels (Hotel_ID, Name, Address) VALUES (?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, nextId);
                ps.setString(2, name.trim());
                ps.setString(3, address.trim());
                ps.executeUpdate();
                return nextId;
            }
        }
    }

    public List<String> getExistingRooms(int hotelId, List<String> roomNumbers) throws SQLException {
        List<String> existing = new ArrayList<>();
        if (roomNumbers == null || roomNumbers.isEmpty()) return existing;
        String sql = "SELECT 1 FROM Room WHERE Hotel_ID = ? AND Room_Number = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String num : roomNumbers) {
                ps.setInt(1, hotelId);
                ps.setString(2, num.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        existing.add(num.trim());
                    }
                }
            }
        }
        return existing;
    }

    public int addRoomsByPattern(int hotelId, int floorNumber, String roomsPattern, int typeId,
                                 String status) throws SQLException {
        List<String> roomNumbers = parseRoomPattern(roomsPattern);
        if (roomNumbers.isEmpty()) {
            throw new IllegalArgumentException("Please enter valid room numbers (e.g. 101-105 or 101, 102, 104).");
        }
        String sql = "INSERT IGNORE INTO Room (Hotel_ID, Room_Number, RoomStatus, FloorNumber, TypeID) " +
                "VALUES (?, ?, ?, ?, ?)";
        int count = 0;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String num : roomNumbers) {
                ps.setInt(1, hotelId);
                ps.setString(2, num);
                ps.setString(3, status);
                ps.setInt(4, floorNumber);
                ps.setInt(5, typeId);
                count += ps.executeUpdate();
            }
        }
        return count;
    }

    public int generateRoomsForHotel(int hotelId, int totalFloors, int roomsPerFloor) throws SQLException {
        if (totalFloors < 1 || roomsPerFloor < 1) {
            throw new IllegalArgumentException("Floors and rooms per floor must be greater than 0.");
        }
        ensureDefaultRoomTypes();
        List<Integer> typeIds = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT TypeID FROM RoomType ORDER BY TypeID")) {
                while (rs.next()) {
                    typeIds.add(rs.getInt("TypeID"));
                }
            }
            if (typeIds.isEmpty()) {
                throw new SQLException("No room types are available yet.");
            }
            String sql = "INSERT IGNORE INTO Room (Hotel_ID, Room_Number, RoomStatus, FloorNumber, TypeID) " +
                    "VALUES (?, ?, 'Available', ?, ?)";
            int insertedCount = 0;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (int floor = 1; floor <= totalFloors; floor++) {
                    for (int idx = 1; idx <= roomsPerFloor; idx++) {
                        String roomNumber = String.format("%d%02d", floor, idx);
                        int typeIndex = ((idx - 1) * typeIds.size()) / roomsPerFloor;
                        int typeId = typeIds.get(typeIndex);
                        ps.setInt(1, hotelId);
                        ps.setString(2, roomNumber);
                        ps.setInt(3, floor);
                        ps.setInt(4, typeId);
                        insertedCount += ps.executeUpdate();
                    }
                }
            }
            return insertedCount;
        }
    }

    public void updateRoom(int hotelId, String oldRoomNumber, String newRoomNumber,
                           int floorNumber, int newTypeId, String roomStatus) throws SQLException {
        if (oldRoomNumber == null || oldRoomNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter the current room number.");
        }
        if (newRoomNumber == null || newRoomNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter the new room number.");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            Integer currentTypeId = null;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT TypeID FROM Room WHERE Hotel_ID = ? AND Room_Number = ?")) {
                ps.setInt(1, hotelId);
                ps.setString(2, oldRoomNumber.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        currentTypeId = rs.getInt("TypeID");
                    }
                }
            }
            if (currentTypeId == null) {
                throw new SQLException("Room '" + oldRoomNumber.trim() + "' was not found in this hotel.");
            }
            if (currentTypeId != newTypeId) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT COUNT(*) FROM Stays WHERE Hotel_ID = ? AND Room_Number = ?")) {
                    ps.setInt(1, hotelId);
                    ps.setString(2, oldRoomNumber.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getInt(1) > 0) {
                            throw new SQLException("Cannot change the room type because this room already has stay history. You can still update its room number, floor, or status.");
                        }
                    }
                }
            }
            String sql = "UPDATE Room SET Room_Number = ?, FloorNumber = ?, TypeID = ?, RoomStatus = ? " +
                    "WHERE Hotel_ID = ? AND Room_Number = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, newRoomNumber.trim());
                ps.setInt(2, floorNumber);
                ps.setInt(3, newTypeId);
                ps.setString(4, roomStatus);
                ps.setInt(5, hotelId);
                ps.setString(6, oldRoomNumber.trim());
                ps.executeUpdate();
            }
        }
    }

    public BigDecimal resolveNightlyRate(Connection conn, int typeId, LocalDate nightDate,
                                         BigDecimal basePrice) throws SQLException {
        String sql = "SELECT hr.Price " +
                "FROM HasRate hr " +
                "JOIN RatePlan rp ON hr.RatePlan_ID = rp.RatePlan_ID " +
                "WHERE hr.TypeID = ? " +
                "AND ? BETWEEN DATE(rp.StartDate) AND DATE(rp.EndDate) " +
                "LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, typeId);
            ps.setDate(2, Date.valueOf(nightDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("Price");
                }
            }
        }
        return basePrice;
    }

    public BigDecimal estimateStayTotal(Connection conn, int typeId, LocalDate checkIn, LocalDate checkOut,
                                        BigDecimal basePrice) throws SQLException {
        long nights = Math.max(1L, ChronoUnit.DAYS.between(checkIn, checkOut));
        BigDecimal total = BigDecimal.ZERO;
        for (long i = 0; i < nights; i++) {
            total = total.add(resolveNightlyRate(conn, typeId, checkIn.plusDays(i), basePrice));
        }
        return total;
    }

    private List<String> parseRoomPattern(String pattern) {
        List<String> result = new ArrayList<>();
        if (pattern == null || pattern.trim().isEmpty()) {
            return result;
        }
        for (String part : pattern.split(",")) {
            String token = part.trim();
            if (token.isEmpty()) continue;
            if (token.contains("-")) {
                String[] bounds = token.split("-");
                if (bounds.length == 2) {
                    try {
                        int start = Integer.parseInt(bounds[0].trim());
                        int end = Integer.parseInt(bounds[1].trim());
                        for (int i = Math.min(start, end); i <= Math.max(start, end); i++) {
                            result.add(String.valueOf(i));
                        }
                        continue;
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            result.add(token);
        }
        return result;
    }

    public List<RoomOption> searchRooms(String hotelKeyword, String roomTypeName, int minGuests,
                                        LocalDateTime checkIn, LocalDateTime checkOut,
                                        boolean onlyAvailable) throws SQLException {
        List<RoomOption> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT h.Hotel_ID, h.Name AS HotelName, rm.Room_Number, rm.FloorNumber, " +
                "rt.TypeID, rt.Name AS RoomTypeName, rt.Capacity, rt.BasePrice, rm.RoomStatus " +
                "FROM Room rm " +
                "JOIN Hotels h ON rm.Hotel_ID = h.Hotel_ID " +
                "JOIN RoomType rt ON rm.TypeID = rt.TypeID " +
                "WHERE LOWER(h.Name) LIKE LOWER(?) "
        );

        boolean filterRoomType = roomTypeName != null
                && !roomTypeName.trim().isEmpty()
                && !"All Types".equalsIgnoreCase(roomTypeName.trim());

        if (filterRoomType) {
            sql.append("AND LOWER(TRIM(rt.Name)) = LOWER(?) ");
        }
        if (minGuests > 0) {
            sql.append("AND rt.Capacity >= ? ");
        }
        if (onlyAvailable) {
            sql.append("AND rm.RoomStatus <> 'Maintenance' ");
        }
        if (checkIn != null && checkOut != null) {
            sql.append("AND NOT EXISTS (SELECT 1 FROM Reservation r " +
                    "WHERE r.Hotel_ID = rm.Hotel_ID AND r.Room_Number = rm.Room_Number " +
                    "AND r.BookingStatus IN ('Pending','Confirmed','CheckedIn') " +
                    "AND r.StartDate < ? AND r.EndDate > ?) " +
                    "AND NOT EXISTS (SELECT 1 FROM Stays s JOIN Reservation r ON r.Reservation_ID = s.Reservation_ID " +
                    "WHERE s.Hotel_ID = rm.Hotel_ID AND s.Room_Number = rm.Room_Number " +
                    "AND s.CheckIn < ? AND COALESCE(s.Checkout, GREATEST(r.EndDate, NOW())) > ?) ");
        }
        sql.append("ORDER BY h.Hotel_ID, rm.FloorNumber, rm.Room_Number");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            String kw = (hotelKeyword == null ? "" : hotelKeyword.trim());
            ps.setString(idx++, "%" + kw + "%");

            if (filterRoomType) {
                ps.setString(idx++, roomTypeName.trim());
            }
            if (minGuests > 0) {
                ps.setInt(idx++, minGuests);
            }
            if (checkIn != null && checkOut != null) {
                ps.setTimestamp(idx++, Timestamp.valueOf(checkOut));
                ps.setTimestamp(idx++, Timestamp.valueOf(checkIn));
                ps.setTimestamp(idx++, Timestamp.valueOf(checkOut));
                ps.setTimestamp(idx++, Timestamp.valueOf(checkIn));
            }

            try (ResultSet rs = ps.executeQuery()) {
                LocalDate rateDate = (checkIn != null) ? checkIn.toLocalDate() : LocalDate.now();
                while (rs.next()) {
                    int typeId = rs.getInt("TypeID");
                    BigDecimal basePrice = rs.getBigDecimal("BasePrice");
                    BigDecimal effectivePrice = resolveNightlyRate(conn, typeId, rateDate, basePrice);
                    list.add(new RoomOption(
                            rs.getInt("Hotel_ID"),
                            rs.getString("HotelName") != null ? rs.getString("HotelName").trim() : "",
                            rs.getString("Room_Number"),
                            rs.getInt("FloorNumber"),
                            typeId,
                            rs.getString("RoomTypeName") != null ? rs.getString("RoomTypeName").trim() : "",
                            rs.getInt("Capacity"),
                            effectivePrice,
                            rs.getString("RoomStatus")
                    ));
                }
            }
        }
        return list;
    }

    public List<CheckoutAlertRoom> getRoomsDueOrOverdueCheckout(String hotelKeyword) throws SQLException {
        List<CheckoutAlertRoom> list = new ArrayList<>();
        String sql = "SELECT h.Hotel_ID, h.Name AS HotelName, s.Room_Number, s.StayID, " +
                "r.Reservation_ID, COALESCE(g.Name, 'Walk-in / Unlinked') AS GuestName, " +
                "DATE(s.CheckIn) AS CheckInDate, r.EndDate, " +
                "CASE WHEN r.EndDate < NOW() THEN 'OVERDUE' ELSE 'DUE TODAY' END AS AlertStatus " +
                "FROM Stays s " +
                "JOIN Reservation r ON s.Reservation_ID = r.Reservation_ID " +
                "JOIN Hotels h ON s.Hotel_ID = h.Hotel_ID " +
                "LEFT JOIN Guests g ON r.Guest_ID = g.Guest_ID " +
                "WHERE s.CheckOut IS NULL " +
                "AND DATE(r.EndDate) <= CURRENT_DATE() " +
                "AND LOWER(h.Name) LIKE LOWER(?) " +
                "ORDER BY r.EndDate ASC, s.Room_Number ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + (hotelKeyword == null ? "" : hotelKeyword.trim()) + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new CheckoutAlertRoom(
                            rs.getInt("Hotel_ID"),
                            rs.getString("HotelName") != null ? rs.getString("HotelName").trim() : "",
                            rs.getString("Room_Number"),
                            rs.getInt("StayID"),
                            rs.getInt("Reservation_ID"),
                            rs.getString("GuestName"),
                            rs.getDate("CheckInDate"),
                            rs.getDate("EndDate"),
                            rs.getString("AlertStatus")
                    ));
                }
            }
        }
        return list;
    }

    public int createReservation(int hotelId, int typeId, String roomNumber, LocalDateTime startDate, LocalDateTime endDate,
                                 int noOfGuests, String docId, String guestName, String phone) throws SQLException {
        if (guestName == null || guestName.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter the guest's full name.");
        }
        if (startDate == null || endDate == null || !endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("Check-out must be after check-in.");
        }
        if (noOfGuests < 1) {
            throw new IllegalArgumentException("Number of guests must be at least 1.");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Serialize bookings for this room and recheck availability after acquiring the lock.
                try (PreparedStatement lock = conn.prepareStatement("SELECT RoomStatus FROM Room WHERE Hotel_ID = ? AND Room_Number = ? AND TypeID = ? FOR UPDATE")) {
                    lock.setInt(1, hotelId); lock.setString(2, roomNumber); lock.setInt(3, typeId);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next() || "Maintenance".equals(rs.getString(1))) throw new SQLException("Room is unavailable.");
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT 1 FROM Reservation WHERE Hotel_ID = ? AND Room_Number = ? AND BookingStatus IN ('Pending','Confirmed','CheckedIn') AND StartDate < ? AND EndDate > ? " +
                        "UNION ALL SELECT 1 FROM Stays s JOIN Reservation r ON r.Reservation_ID = s.Reservation_ID WHERE s.Hotel_ID = ? AND s.Room_Number = ? AND s.CheckIn < ? AND COALESCE(s.Checkout, GREATEST(r.EndDate, NOW())) > ? LIMIT 1")) {
                    ps.setInt(1, hotelId); ps.setString(2, roomNumber); ps.setTimestamp(3, Timestamp.valueOf(endDate)); ps.setTimestamp(4, Timestamp.valueOf(startDate));
                    ps.setInt(5, hotelId); ps.setString(6, roomNumber); ps.setTimestamp(7, Timestamp.valueOf(endDate)); ps.setTimestamp(8, Timestamp.valueOf(startDate));
                    try (ResultSet rs = ps.executeQuery()) { if (rs.next()) throw new SQLException("Room is already booked for this time."); }
                }
                int guestId = -1;
                String cleanDocId = docId == null ? "" : docId.trim();
                String cleanPhone = phone == null ? "" : phone.trim();

                if (!cleanDocId.isEmpty()) {
                    try (PreparedStatement ps = conn.prepareStatement("SELECT Guest_ID, Name FROM Guests WHERE Doc_ID = ? LIMIT 1")) {
                        ps.setString(1, cleanDocId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                String existingName = rs.getString("Name").trim();
                                if (!existingName.equalsIgnoreCase(guestName.trim())) {
                                    throw new SQLException("Doc ID '" + cleanDocId + "' already belongs to another guest: " + existingName);
                                }
                                guestId = rs.getInt("Guest_ID");
                            }
                        }
                    }
                }
                if (guestId == -1 && !cleanPhone.isEmpty()) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT g.Guest_ID, g.Name FROM Guests_Phone p JOIN Guests g ON g.Guest_ID = p.Guest_ID WHERE p.Phone = ? LIMIT 1")) {
                        ps.setString(1, cleanPhone);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                String existingName = rs.getString("Name").trim();
                                if (!existingName.equalsIgnoreCase(guestName.trim())) {
                                    throw new SQLException("Phone number '" + cleanPhone + "' already belongs to another guest: " + existingName);
                                }
                                guestId = rs.getInt("Guest_ID");
                            }
                        }
                    }
                }
                if (guestId == -1) {
                    try (PreparedStatement ps = conn.prepareStatement("SELECT Guest_ID FROM Guests WHERE Name = ? LIMIT 1")) {
                        ps.setString(1, guestName.trim());
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) guestId = rs.getInt("Guest_ID");
                        }
                    }
                }
                if (guestId == -1) {
                    guestId = nextId(conn, "Guests", "Guest_ID");
                    String finalDocId = cleanDocId.isEmpty()
                            ? ("G" + guestId + (System.currentTimeMillis() % 100000))
                            : cleanDocId;
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO Guests (Guest_ID, Doc_ID, Name) VALUES (?, ?, ?)")) {
                        ps.setInt(1, guestId);
                        ps.setString(2, finalDocId);
                        ps.setString(3, guestName.trim());
                        ps.executeUpdate();
                    }
                }
                if (!cleanPhone.isEmpty()) {
                    Integer ownerId = null;
                    try (PreparedStatement ps = conn.prepareStatement("SELECT Guest_ID FROM Guests_Phone WHERE Phone = ?")) {
                        ps.setString(1, cleanPhone);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) ownerId = rs.getInt("Guest_ID");
                        }
                    }
                    if (ownerId == null) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO Guests_Phone (Phone, Guest_ID) VALUES (?, ?)")) {
                            ps.setString(1, cleanPhone);
                            ps.setInt(2, guestId);
                            ps.executeUpdate();
                        }
                    } else if (ownerId != guestId) {
                        throw new SQLException("Phone number '" + cleanPhone + "' is already registered to another guest.");
                    }
                }

                int resId = nextId(conn, "Reservation", "Reservation_ID");
                String insertRes = "INSERT INTO Reservation " +
                        "(Reservation_ID, StartDate, EndDate, BookingStatus, NoOfGuests, Guest_ID, TypeID, Hotel_ID, Room_Number) " +
                        "VALUES (?, ?, ?, 'Confirmed', ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(insertRes)) {
                    ps.setInt(1, resId);
                    ps.setTimestamp(2, Timestamp.valueOf(startDate));
                    ps.setTimestamp(3, Timestamp.valueOf(endDate));
                    ps.setInt(4, noOfGuests);
                    ps.setInt(5, guestId);
                    ps.setInt(6, typeId);
                    ps.setInt(7, hotelId);
                    ps.setString(8, roomNumber);
                    ps.executeUpdate();
                }

                conn.commit();
                return resId;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                } catch (Exception ignored) {
                }
                if (ex instanceof SQLException) throw (SQLException) ex;
                throw new SQLException(friendlyDbMessage(ex), ex);
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (Exception ignored) {
                }
            }
        }
    }

    public List<GuestSummary> searchGuests(String keyword) throws SQLException {
        List<GuestSummary> list = new ArrayList<>();
        String kw = "%" + (keyword == null ? "" : keyword.trim()) + "%";
        String sql = "SELECT g.Guest_ID, g.Doc_ID, g.Name, COALESCE(MIN(gp.Phone), '') AS Phone, " +
                "CASE " +
                "WHEN MAX(CASE WHEN s.StayID IS NOT NULL AND s.CheckOut IS NULL THEN 1 " +
                "WHEN r.BookingStatus = 'CheckedIn' THEN 1 ELSE 0 END) = 1 THEN 'Checked In' " +
                "WHEN MAX(CASE WHEN s.CheckOut IS NOT NULL OR r.BookingStatus = 'CheckedOut' THEN 1 ELSE 0 END) = 1 THEN 'Checked Out' " +
                "ELSE 'No Stay' " +
                "END AS StayStatus, " +
                "COALESCE((SELECT SUM(il.Amount) FROM Stays s2 " +
                "JOIN Reservation r2 ON s2.Reservation_ID = r2.Reservation_ID " +
                "JOIN InvoiceLine il ON s2.Invoice_ID = il.Invoice_ID " +
                "WHERE r2.Guest_ID = g.Guest_ID), 0) AS TotalInvoice, " +
                "COALESCE((SELECT SUM(p.Amount) FROM Stays s3 " +
                "JOIN Reservation r3 ON s3.Reservation_ID = r3.Reservation_ID " +
                "JOIN Payment p ON s3.Invoice_ID = p.Invoice_ID " +
                "WHERE r3.Guest_ID = g.Guest_ID), 0) AS TotalPaid, " +
                "COUNT(DISTINCT s.Invoice_ID) AS InvoiceCount, " +
                "MAX(CASE WHEN inv.Status = 'Paid' THEN 1 ELSE 0 END) AS HasPaidInvoice, " +
                "MAX(CASE WHEN inv.Status = 'PartiallyPaid' THEN 1 ELSE 0 END) AS HasPartialInvoice, " +
                "MAX(CASE WHEN inv.Status IN ('Open', 'Unpaid') THEN 1 ELSE 0 END) AS HasOpenOrUnpaidInvoice " +
                "FROM Guests g " +
                "LEFT JOIN Guests_Phone gp ON g.Guest_ID = gp.Guest_ID " +
                "LEFT JOIN Reservation r ON g.Guest_ID = r.Guest_ID " +
                "LEFT JOIN Stays s ON r.Reservation_ID = s.Reservation_ID " +
                "LEFT JOIN Invoices inv ON s.Invoice_ID = inv.Invoice_ID " +
                "WHERE LOWER(g.Name) LIKE LOWER(?) " +
                "OR LOWER(g.Doc_ID) LIKE LOWER(?) " +
                "OR COALESCE(gp.Phone, '') LIKE ? " +
                "GROUP BY g.Guest_ID, g.Doc_ID, g.Name " +
                "ORDER BY g.Guest_ID";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, kw);
            ps.setString(2, kw);
            ps.setString(3, kw);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal totalInvoice = rs.getBigDecimal("TotalInvoice");
                    BigDecimal totalPaid = rs.getBigDecimal("TotalPaid");
                    if (totalInvoice == null) totalInvoice = BigDecimal.ZERO;
                    if (totalPaid == null) totalPaid = BigDecimal.ZERO;
                    int invoiceCount = rs.getInt("InvoiceCount");
                    boolean hasPaidInvoice = rs.getInt("HasPaidInvoice") == 1;
                    boolean hasPartialInvoice = rs.getInt("HasPartialInvoice") == 1;
                    boolean hasOpenOrUnpaidInvoice = rs.getInt("HasOpenOrUnpaidInvoice") == 1;

                    String paymentStatus;
                    if (totalInvoice.compareTo(BigDecimal.ZERO) > 0) {
                        if (totalPaid.compareTo(totalInvoice) >= 0) {
                            paymentStatus = "Paid";
                        } else if (totalPaid.compareTo(BigDecimal.ZERO) > 0) {
                            paymentStatus = "Partially Paid";
                        } else {
                            paymentStatus = "Unpaid";
                        }
                    } else if (totalPaid.compareTo(BigDecimal.ZERO) > 0 || hasPaidInvoice) {
                        paymentStatus = "Paid";
                    } else if (hasPartialInvoice) {
                        paymentStatus = "Partially Paid";
                    } else if (invoiceCount > 0 || hasOpenOrUnpaidInvoice) {
                        paymentStatus = "Unpaid";
                    } else {
                        paymentStatus = "N/A";
                    }

                    list.add(new GuestSummary(
                            rs.getInt("Guest_ID"),
                            rs.getString("Doc_ID"),
                            rs.getString("Name"),
                            rs.getString("Phone"),
                            rs.getString("StayStatus"),
                            paymentStatus
                    ));
                }
            }
        }
        return list;
    }

    public void deleteHotel(int hotelId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM Room WHERE Hotel_ID = ?")) {
                    ps.setInt(1, hotelId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM Hotels WHERE Hotel_ID = ?")) {
                    ps.setInt(1, hotelId);
                    int deleted = ps.executeUpdate();
                    if (deleted == 0) {
                        throw new SQLException("Hotel #" + hotelId + " could not be found.");
                    }
                }
                conn.commit();
            } catch (SQLException ex) {
                try {
                    conn.rollback();
                } catch (Exception ignored) {
                }
                if (ex.getErrorCode() == 1451) {
                    throw new SQLException("Cannot delete this hotel because it still has staff, reservations, rooms, or stay records linked to it.");
                }
                throw ex;
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (Exception ignored) {
                }
            }
        }
    }

    public void updateGuest(int guestId, String newDocId, String newName,
                            String oldPhone, String newPhone) throws SQLException {
        if (newName == null || newName.trim().isEmpty()) {
            throw new IllegalArgumentException("Guest name cannot be empty.");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE Guests SET Doc_ID = ?, Name = ? WHERE Guest_ID = ?")) {
                    ps.setString(1, newDocId == null ? "" : newDocId.trim());
                    ps.setString(2, newName.trim());
                    ps.setInt(3, guestId);
                    ps.executeUpdate();
                }

                String cleanOld = oldPhone == null ? "" : oldPhone.trim();
                String cleanNew = newPhone == null ? "" : newPhone.trim();

                if (!cleanNew.equals(cleanOld)) {
                    if (!cleanNew.isEmpty()) {
                        Integer ownerId = null;
                        try (PreparedStatement ps = conn.prepareStatement("SELECT Guest_ID FROM Guests_Phone WHERE Phone = ?")) {
                            ps.setString(1, cleanNew);
                            try (ResultSet rs = ps.executeQuery()) {
                                if (rs.next()) ownerId = rs.getInt("Guest_ID");
                            }
                        }
                        if (ownerId != null && ownerId != guestId) {
                            throw new SQLException("Phone number '" + cleanNew + "' is already used by another guest.");
                        }
                        if (!cleanOld.isEmpty()) {
                            try (PreparedStatement ps = conn.prepareStatement(
                                    "DELETE FROM Guests_Phone WHERE Phone = ? AND Guest_ID = ?")) {
                                ps.setString(1, cleanOld);
                                ps.setInt(2, guestId);
                                ps.executeUpdate();
                            }
                        }
                        if (ownerId == null) {
                            try (PreparedStatement ps = conn.prepareStatement(
                                    "INSERT INTO Guests_Phone (Phone, Guest_ID) VALUES (?, ?)")) {
                                ps.setString(1, cleanNew);
                                ps.setInt(2, guestId);
                                ps.executeUpdate();
                            }
                        }
                    } else if (!cleanOld.isEmpty()) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "DELETE FROM Guests_Phone WHERE Phone = ? AND Guest_ID = ?")) {
                            ps.setString(1, cleanOld);
                            ps.setInt(2, guestId);
                            ps.executeUpdate();
                        }
                    }
                }

                conn.commit();
            } catch (Exception ex) {
                try {
                    conn.rollback();
                } catch (Exception ignored) {
                }
                if (ex instanceof SQLException) throw (SQLException) ex;
                throw new SQLException(friendlyDbMessage(ex), ex);
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (Exception ignored) {
                }
            }
        }
    }
}

