package jp.m.multi.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

/** パラメータを位置順に束縛する。SQL と行の解釈は各 DAO が持つ。 */
public final class Jdbc {
    private Jdbc() { }

    @FunctionalInterface
    public interface Reader<T> { T read(ResultSet row) throws SQLException; }

    @FunctionalInterface
    public interface Work { void run(Connection c) throws SQLException; }

    public static <T> List<T> query(Connection c, String sql, Reader<T> reader, Object... args)
            throws SQLException {
        try (var st = c.prepareStatement(sql)) {
            bind(st, args);
            try (var rows = st.executeQuery()) {
                var result = new ArrayList<T>();
                while (rows.next()) result.add(reader.read(rows));
                return result;
            }
        }
    }

    public static int update(Connection c, String sql, Object... args) throws SQLException {
        try (var st = c.prepareStatement(sql)) {
            bind(st, args);
            return st.executeUpdate();
        }
    }

    private static void bind(PreparedStatement st, Object[] args) throws SQLException {
        for (int i = 0; i < args.length; i++) st.setObject(i + 1, args[i]);
    }

    public static void transaction(DataSource source, Work work) throws SQLException {
        transactionResult(source, c -> { work.run(c); return null; });
    }

    @FunctionalInterface
    public interface Transaction<T> { T run(Connection c) throws SQLException; }

    public static <T> T transactionResult(DataSource source, Transaction<T> work) throws SQLException {
        try (var c = source.getConnection()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (RuntimeException | SQLException e) {
                try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        }
    }
}
