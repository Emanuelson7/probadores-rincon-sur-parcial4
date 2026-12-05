
package cl.duoc.fitflow.tiendas.repository;

import cl.duoc.fitflow.tiendas.model.Probador;
import cl.duoc.fitflow.tiendas.model.Tienda;
import cl.duoc.fitflow.tiendas.model.TiendaResumen;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos.
 * El servicio depende de esta interfaz, no directamente de MySQL.
 */
public interface TiendaRepository {

    // ---------------- TIENDAS ----------------

    List<TiendaResumen> listarResumen();

    Optional<Tienda> buscarTienda(long id);

    Optional<Tienda> buscarTiendaPorNombre(String nombre);

    long crearTienda(String nombre);

    void actualizarTienda(long id, String nombre);

    void eliminarTienda(long id);

    long contarTiendas();


    // ---------------- PROBADORES ----------------

    List<Probador> listarProbadores(long tiendaId);

    Optional<Probador> buscarProbador(long id);

    Probador insertarProbador(long tiendaId, int numero);

    /**
     * Devuelve el mayor número de probador de una tienda.
     * Retorna 0 si no tiene ninguno.
     */
    int maxNumero(long tiendaId);

    void actualizarProbador(Probador probador);

    void eliminarProbador(long id);


    // ---------------- CONFIGURACIÓN Y FILA ----------------

    int tiempoLimite(long tiendaId);

    void guardarTiempoLimite(long tiendaId, int minutos);

    int clientesEsperando(long tiendaId);

    void guardarFila(long tiendaId, int clientes);
}
