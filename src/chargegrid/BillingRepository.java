package chargegrid;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;

/**
 * JDBC layer - CRUD on table charging_history.
 *
 *   C (Create) : insertBill()        PreparedStatement + executeUpdate()
 *   R (Read)   : findAll()           Statement + executeQuery() + ResultSet cursor iteration
 *                findByVehicle()     PreparedStatement + parameter binding (secure SQL)
 *   U (Update) : updateStatus(), updateOwnerName()
 *   D (Delete) : deleteByVehicle()
 *
 * If MySQL / driver is not available the same CRUD works on an in-memory list
 * (every method checks "enabled" first), so all menu options always work.
 */
public class BillingRepository {

    private static final String CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS charging_history ("
            + "bill_no INT PRIMARY KEY, "
            + "vehicle_no VARCHAR(15) NOT NULL, "
            + "owner_name VARCHAR(40) NOT NULL, "
            + "start_charge INT NOT NULL, "
            + "target_charge INT NOT NULL, "
            + "priority BOOLEAN NOT NULL, "
            + "amount DECIMAL(10,2) NOT NULL, "
            + "slot_no INT, "
            + "status VARCHAR(20) NOT NULL, "
            + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)";

    private static final String SELECT_COLUMNS =
            "SELECT bill_no, vehicle_no, owner_name, start_charge, target_charge, "
            + "priority, amount, slot_no, status, created_at FROM charging_history ";

    private boolean enabled = false;

    // Fallback store used when MySQL is not available (same CRUD, but data is lost on exit)
    private final ArrayList<HistoryRecord> memoryStore = new ArrayList<>();

    public boolean isEnabled() {
        return enabled;
    }

    /** Loads driver, creates table, continues bill numbers. */
    public void connect() {
        try {
            Class.forName(DBConfig.DRIVER);
            DriverManager.setLoginTimeout(5);

            try (Connection con = getConnection();
                 Statement st = con.createStatement()) {

                st.executeUpdate(CREATE_TABLE);

                try (ResultSet rs = st.executeQuery("SELECT MAX(bill_no) FROM charging_history")) {
                    if (rs.next()) {
                        Bill.setCounter(rs.getInt(1));
                    }
                }
                enabled = true;
                System.out.println("[DB] Connected to MySQL - billing history will be saved.");
            }
        } catch (ClassNotFoundException e) {
            System.out.println("[DB] MySQL driver not found in classpath -> using IN-MEMORY history (lost on exit).");
        } catch (SQLException e) {
            System.out.println("[DB] Could not connect (" + e.getMessage() + ") -> using IN-MEMORY history (lost on exit).");
        }
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DBConfig.URL, DBConfig.USER, DBConfig.PASSWORD);
    }

    // ------------------------------------------------------------ CREATE
    public void insertBill(Bill bill, String status, int slotNo) {
        if (!enabled) {
            Vehicle mv = bill.getVehicle();
            String now = new Timestamp(System.currentTimeMillis()).toString().substring(0, 19);
            synchronized (memoryStore) {
                memoryStore.add(new HistoryRecord(bill.getBillNo(), mv.getVehicleNo(), mv.getOwnerName(),
                        mv.getInitialCharge(), mv.getTargetCharge(), mv.isPriority(),
                        bill.getTotalAmount(), slotNo, status, now));
            }
            return;
        }
        String sql = "INSERT INTO charging_history (bill_no, vehicle_no, owner_name, start_charge, "
                + "target_charge, priority, amount, slot_no, status) VALUES (?,?,?,?,?,?,?,?,?)";
        Vehicle v = bill.getVehicle();

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, bill.getBillNo());
            ps.setString(2, v.getVehicleNo());
            ps.setString(3, v.getOwnerName());
            ps.setInt(4, v.getInitialCharge());
            ps.setInt(5, v.getTargetCharge());
            ps.setBoolean(6, v.isPriority());
            ps.setDouble(7, bill.getTotalAmount());
            ps.setInt(8, slotNo);
            ps.setString(9, status);
            ps.executeUpdate();
        } catch (SQLException e) {
            printError("insert", e);
        }
    }

    // ------------------------------------------------------------ READ
    public ArrayList<HistoryRecord> findAll() {
        ArrayList<HistoryRecord> list = new ArrayList<>();
        if (!enabled) {
            synchronized (memoryStore) {
                list.addAll(memoryStore);
            }
            Collections.reverse(list);          // latest bill first
            return list;
        }
        String sql = SELECT_COLUMNS + "ORDER BY bill_no DESC";

        try (Connection con = getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {                    // cursor iteration
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            printError("read", e);
        }
        return list;
    }

    public ArrayList<HistoryRecord> findByVehicle(String vehicleNo) {
        ArrayList<HistoryRecord> list = new ArrayList<>();
        if (!enabled) {
            synchronized (memoryStore) {
                for (HistoryRecord r : memoryStore) {
                    if (r.getVehicleNo().equals(vehicleNo)) {
                        list.add(r);
                    }
                }
            }
            Collections.reverse(list);
            return list;
        }
        String sql = SELECT_COLUMNS + "WHERE vehicle_no = ? ORDER BY bill_no DESC";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, vehicleNo);            // parameter binding (no SQL injection)
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            printError("search", e);
        }
        return list;
    }

    /** ResultSet row -> HistoryRecord using typed getters. */
    private HistoryRecord mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        String time = (ts == null) ? "-" : ts.toString().substring(0, 19);
        return new HistoryRecord(
                rs.getInt("bill_no"),
                rs.getString("vehicle_no"),
                rs.getString("owner_name"),
                rs.getInt("start_charge"),
                rs.getInt("target_charge"),
                rs.getBoolean("priority"),
                rs.getDouble("amount"),
                rs.getInt("slot_no"),
                rs.getString("status"),
                time);
    }

    // ------------------------------------------------------------ UPDATE
    public void updateStatus(int billNo, String status, int slotNo) {
        if (!enabled) {
            synchronized (memoryStore) {
                for (HistoryRecord r : memoryStore) {
                    if (r.getBillNo() == billNo) {
                        r.setStatus(status);
                        r.setSlotNo(slotNo);
                    }
                }
            }
            return;
        }
        String sql = "UPDATE charging_history SET status = ?, slot_no = ? WHERE bill_no = ?";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, status);
            ps.setInt(2, slotNo);
            ps.setInt(3, billNo);
            ps.executeUpdate();
        } catch (SQLException e) {
            printError("update", e);
        }
    }

    /** Returns number of rows changed. */
    public int updateOwnerName(String vehicleNo, String newName) {
        if (!enabled) {
            int rows = 0;
            synchronized (memoryStore) {
                for (HistoryRecord r : memoryStore) {
                    if (r.getVehicleNo().equals(vehicleNo)) {
                        r.setOwnerName(newName);
                        rows++;
                    }
                }
            }
            return rows;
        }
        String sql = "UPDATE charging_history SET owner_name = ? WHERE vehicle_no = ?";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, newName);
            ps.setString(2, vehicleNo);
            return ps.executeUpdate();
        } catch (SQLException e) {
            printError("update", e);
            return 0;
        }
    }

    // ------------------------------------------------------------ DELETE
    /** Returns number of rows deleted. */
    public int deleteByVehicle(String vehicleNo) {
        if (!enabled) {
            int rows = 0;
            synchronized (memoryStore) {
                Iterator<HistoryRecord> it = memoryStore.iterator();
                while (it.hasNext()) {
                    if (it.next().getVehicleNo().equals(vehicleNo)) {
                        it.remove();
                        rows++;
                    }
                }
            }
            return rows;
        }
        String sql = "DELETE FROM charging_history WHERE vehicle_no = ?";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, vehicleNo);
            return ps.executeUpdate();
        } catch (SQLException e) {
            printError("delete", e);
            return 0;
        }
    }

    // ------------------------------------------------------------ helpers
    private void printError(String operation, SQLException e) {
        System.out.println("[DB] " + operation + " failed: " + e.getMessage());
    }
}
