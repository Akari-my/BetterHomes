package org.cloudstudios.homes.repositories;

import org.cloudstudios.homes.models.Home;
import org.cloudstudios.mlib.database.Database;
import org.cloudstudios.mlib.database.query.ResultSetMapper;
import org.cloudstudios.mlib.database.repository.SqlRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * SQL repository for the {@code homes} table.
 */
public final class HomeRepository extends SqlRepository<Home, String> {

    public HomeRepository(Database db) {
        super(db);
    }

    @Override
    protected String tableName() {
        return "homes";
    }

    @Override
    protected String idColumn() {
        return "uuid";
    }

    @Override
    protected ResultSetMapper<Home> mapper() {
        return rs -> new Home(
                UUID.fromString(rs.getString("uuid")),
                rs.getString("name"),
                rs.getString("world"),
                rs.getDouble("x"),
                rs.getDouble("y"),
                rs.getDouble("z"),
                rs.getFloat("yaw"),
                rs.getFloat("pitch"));
    }

    @Override
    protected String insertSql() {
        return "INSERT INTO homes (uuid, name, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    }

    @Override
    protected String updateSql() {
        return "UPDATE homes SET world = ?, x = ?, y = ?, z = ?, yaw = ?, pitch = ?";
    }

    @Override
    protected Object[] extractInsertParams(Home home) {
        return new Object[]{
                home.uuid().toString(), home.name(), home.world(),
                home.x(), home.y(), home.z(), home.yaw(), home.pitch()
        };
    }

    @Override
    protected Object[] extractUpdateParams(Home home) {
        return new Object[]{
                home.world(), home.x(), home.y(), home.z(), home.yaw(), home.pitch()
        };
    }

    @Override
    protected String toId(Home home) {
        return home.uuid() + ":" + home.name();
    }

    @Override
    public Optional<Home> findById(String id) {
        throw new UnsupportedOperationException(
                "Homes use a composite key (uuid, name). Use findByPlayerAndName(uuid, name) instead.");
    }

    @Override
    public boolean deleteById(String id) {
        throw new UnsupportedOperationException(
                "Homes use a composite key (uuid, name). Use deleteByPlayerAndName(uuid, name) instead.");
    }

    @Override
    public boolean update(Home home) {
        return save(home);
    }

    /** Insert or update the home. Returns {@code true} if an existing home was overwritten. */
    public boolean save(Home home) {
        int updated = db.query(updateSql() + " WHERE uuid = ? AND name = ?")
                .params(home.world(), home.x(), home.y(), home.z(), home.yaw(), home.pitch(),
                        home.uuid().toString(), home.name())
                .execute();
        if (updated > 0) {
            return true;
        }
        db.query(insertSql()).params(extractInsertParams(home)).execute();
        return false;
    }

    public List<Home> findByPlayer(UUID uuid) {
        return db.query("SELECT * FROM homes WHERE uuid = ? ORDER BY name")
                .params(uuid.toString())
                .list(mapper());
    }

    public Optional<Home> findByPlayerAndName(UUID uuid, String name) {
        return db.query("SELECT * FROM homes WHERE uuid = ? AND name = ? LIMIT 1")
                .params(uuid.toString(), name)
                .first(mapper());
    }

    public boolean deleteByPlayerAndName(UUID uuid, String name) {
        return db.query("DELETE FROM homes WHERE uuid = ? AND name = ?")
                .params(uuid.toString(), name)
                .execute() > 0;
    }

    public long countByPlayer(UUID uuid) {
        Long n = db.query("SELECT COUNT(*) FROM homes WHERE uuid = ?")
                .params(uuid.toString())
                .firstScalar()
                .map(o -> ((Number) o).longValue())
                .orElse(0L);
        return n;
    }
}
