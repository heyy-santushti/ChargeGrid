package chargegrid;

/**
 * JDBC settings. Change USER / PASSWORD according to your MySQL installation.
 * The database "chargegrid" is created automatically (createDatabaseIfNotExist=true).
 */
public final class DBConfig {

    public static final String DRIVER = "com.mysql.cj.jdbc.Driver";
    public static final String URL =
            "jdbc:mysql://localhost:3306/chargegrid?createDatabaseIfNotExist=true";
    public static final String USER = "root";
    public static final String PASSWORD = "root";

    private DBConfig() {
    }
}
