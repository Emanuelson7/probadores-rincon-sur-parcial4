
package com.duoc.probadores.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.model.ConfiguracionEntity
import com.duoc.probadores.model.FilaEntity
import com.duoc.probadores.model.UsuarioEntity
import com.duoc.probadores.model.ResumenTienda
import kotlinx.coroutines.flow.Flow

/*
 * DAO (Data Access Object) = interfaz con las consultas a la base de datos.
 * Room genera la implementación en tiempo de compilación.
 */

@Dao
interface TiendaDao {

    @Query("SELECT * FROM tiendas ORDER BY nombre")
    fun observarTodas(): Flow<List<TiendaEntity>>

    @Query("SELECT * FROM tiendas ORDER BY id")
    suspend fun obtenerTodas(): List<TiendaEntity>

    @Query("SELECT * FROM tiendas WHERE id = :id")
    fun observarPorId(id: Int): Flow<TiendaEntity?>

    @Query("SELECT COUNT(*) FROM tiendas")
    suspend fun contar(): Int

    // Insertar una tienda.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(tienda: TiendaEntity): Long

    // NUEVO: modificar el nombre de una tienda.
    @Query("UPDATE tiendas SET nombre = :nombre WHERE id = :id")
    suspend fun actualizarNombre(id: Int, nombre: String): Int

    // Sincronización con el servidor.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardarTodas(tiendas: List<TiendaEntity>)

    @Query("DELETE FROM tiendas WHERE id NOT IN (:ids)")
    suspend fun borrarFueraDe(ids: List<Int>)

    // Resumen de probadores por tienda.
    @Query(
        """
        SELECT
            t.id AS id,
            t.nombre AS nombre,
            COUNT(p.id) AS total,
            COALESCE(
                SUM(
                    CASE
                        WHEN p.estadoServicio != 'ACTIVO' THEN 1
                        ELSE 0
                    END
                ), 0
            ) AS fueraServicio
        FROM tiendas t
        LEFT JOIN probadores p ON p.tiendaId = t.id
        GROUP BY t.id, t.nombre
        ORDER BY t.nombre
        """
    )
    fun observarResumen(): Flow<List<ResumenTienda>>
}

@Dao
interface ProbadorDao {

    @Query("SELECT * FROM probadores WHERE tiendaId = :tiendaId ORDER BY numero")
    fun observarPorTienda(tiendaId: Int): Flow<List<ProbadorEntity>>

    @Query("SELECT * FROM probadores WHERE id = :id")
    fun observarPorId(id: Int): Flow<ProbadorEntity?>

    @Query("SELECT * FROM probadores WHERE id = :id")
    suspend fun obtener(id: Int): ProbadorEntity?

    @Query("SELECT COUNT(*) FROM probadores WHERE tiendaId = :tiendaId")
    suspend fun contarPorTienda(tiendaId: Int): Int

    @Query("SELECT MAX(numero) FROM probadores WHERE tiendaId = :tiendaId")
    suspend fun maxNumero(tiendaId: Int): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarTodos(lista: List<ProbadorEntity>)

    @Insert
    suspend fun insertar(probador: ProbadorEntity): Long

    @Update
    suspend fun actualizar(probador: ProbadorEntity)

    @Query("DELETE FROM probadores WHERE id = :id")
    suspend fun eliminar(id: Int)

    // Sincronización con el servidor.
    @Query("SELECT * FROM probadores WHERE tiendaId = :tiendaId")
    suspend fun obtenerDeTienda(tiendaId: Int): List<ProbadorEntity>

    @Query("DELETE FROM probadores WHERE tiendaId = :tiendaId AND id NOT IN (:ids)")
    suspend fun borrarDeTiendaFueraDe(tiendaId: Int, ids: List<Int>)

    // La foto se guarda solo en el celular.
    @Query("UPDATE probadores SET fotoPath = NULL WHERE id = :id")
    suspend fun limpiarFoto(id: Int)
}

@Dao
interface ConfiguracionDao {

    @Query("SELECT * FROM configuracion WHERE id = :tiendaId")
    fun observar(tiendaId: Int): Flow<ConfiguracionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(config: ConfiguracionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarSiNoExiste(config: ConfiguracionEntity)
}

@Dao
interface FilaDao {

    @Query("SELECT * FROM fila WHERE id = :tiendaId")
    fun observar(tiendaId: Int): Flow<FilaEntity?>

    @Query("SELECT * FROM fila WHERE id = :tiendaId")
    suspend fun obtener(tiendaId: Int): FilaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(fila: FilaEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarSiNoExiste(fila: FilaEntity)
}

@Dao
interface UsuarioDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(usuario: UsuarioEntity): Long

    @Query("SELECT * FROM usuarios WHERE correo = :correo LIMIT 1")
    suspend fun buscarPorCorreo(correo: String): UsuarioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(usuario: UsuarioEntity)

    @Query("UPDATE usuarios SET tiendaId = :tiendaId WHERE id = :usuarioId AND rol = 'PERSONAL'")
    suspend fun cambiarTienda(usuarioId: Int, tiendaId: Int)
}
