package lol.wilkyy.matoCore.utils;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * The network's database, the one LuckPerms uses: the servers get its address and login as LUCKPERMS_DATA_...
 * environment variables. Call it off the main thread.
 */
public final class SharedDatabase {

    private static final int TIMEOUT_MILLIS = 5000;
    private static final String ADDRESS = System.getenv("LUCKPERMS_DATA_ADDRESS");

    private SharedDatabase() {
    }

    /** False on a server that isn't part of the network, such as a test server. */
    public static boolean exists() {
        return ADDRESS != null;
    }

    public static Connection connect() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver"); // comes with Paper
        } catch (ClassNotFoundException e) {
            throw new SQLException("no database driver", e);
        }
        return DriverManager.getConnection("jdbc:mysql://" + ADDRESS + "/" + System.getenv("LUCKPERMS_DATA_DATABASE")
                        + "?connectTimeout=" + TIMEOUT_MILLIS + "&socketTimeout=" + TIMEOUT_MILLIS,
                System.getenv("LUCKPERMS_DATA_USERNAME"), System.getenv("LUCKPERMS_DATA_PASSWORD"));
    }
}
