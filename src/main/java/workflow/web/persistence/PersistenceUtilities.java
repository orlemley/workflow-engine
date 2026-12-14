package workflow.web.persistence;

import java.sql.Array;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

public final class PersistenceUtilities {
    public static <T extends Enum<T>> List<T> getRoleList(Array rolesSQLArray, Class<T> enumClass) throws SQLException {
        String[] rolesArray = (String[]) rolesSQLArray.getArray();

        return Arrays.stream(rolesArray)
                .map(role -> Enum.valueOf(enumClass, role))
                .toList();
    }
}