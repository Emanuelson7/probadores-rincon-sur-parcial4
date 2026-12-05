
package cl.duoc.fitflow.tiendas.service;

import cl.duoc.fitflow.tiendas.model.EstadoServicio;
import cl.duoc.fitflow.tiendas.model.Probador;
import cl.duoc.fitflow.tiendas.model.Tienda;
import cl.duoc.fitflow.tiendas.model.TiendaResumen;
import cl.duoc.fitflow.tiendas.repository.TiendaRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;

@Service
public class TiendaService {

    static final int TIEMPO_LIMITE_POR_DEFECTO = 15;

    private final TiendaRepository repo;
    private final Clock reloj;

    public TiendaService(TiendaRepository repo, Clock reloj) {
        this.repo = repo;
        this.reloj = reloj;
    }

    // ---------------- TIENDAS ----------------

    public List<TiendaResumen> listarTiendas() {
        return repo.listarResumen();
    }

    // Consultar una tienda por ID
    public Tienda obtenerTienda(long id) {
        return repo.buscarTienda(id)
                .orElseThrow(() ->
                        new ErroresApi.NoEncontrado("Tienda no encontrada"));
    }

    // Crear una tienda
    public TiendaResumen crearTienda(String nombre, int cantidadProbadores) {
        String limpio = nombre == null ? "" : nombre.trim();

        if (limpio.length() < 3 || limpio.length() > 40) {
            throw new ErroresApi.Validacion(
                    "El nombre debe tener entre 3 y 40 caracteres");
        }

        if (cantidadProbadores < 1 || cantidadProbadores > 30) {
            throw new ErroresApi.Validacion(
                    "La cantidad de probadores debe estar entre 1 y 30");
        }

        if (repo.buscarTiendaPorNombre(limpio).isPresent()) {
            throw new ErroresApi.Conflicto(
                    "Ya existe una tienda con ese nombre");
        }

        long id = repo.crearTienda(limpio);

        repo.guardarTiempoLimite(id, TIEMPO_LIMITE_POR_DEFECTO);
        repo.guardarFila(id, 0);

        for (int numero = 1; numero <= cantidadProbadores; numero++) {
            repo.insertarProbador(id, numero);
        }

        return new TiendaResumen(id, limpio, cantidadProbadores, 0);
    }

    // Modificar una tienda
    public Tienda actualizarTienda(long id, String nombre) {
        exigirTienda(id);

        String limpio = nombre == null ? "" : nombre.trim();

        if (limpio.length() < 3 || limpio.length() > 40) {
            throw new ErroresApi.Validacion(
                    "El nombre debe tener entre 3 y 40 caracteres");
        }

        var tiendaExistente = repo.buscarTiendaPorNombre(limpio);

        if (tiendaExistente.isPresent()
                && tiendaExistente.get().id() != id) {
            throw new ErroresApi.Conflicto(
                    "Ya existe otra tienda con ese nombre");
        }

        repo.actualizarTienda(id, limpio);

        return obtenerTienda(id);
    }

    // Eliminar una tienda
    public void eliminarTienda(long id) {
        exigirTienda(id);

        List<Probador> probadores = repo.listarProbadores(id);

        boolean tieneProbadoresOcupados = probadores.stream()
                .anyMatch(Probador::ocupado);

        if (tieneProbadoresOcupados) {
            throw new ErroresApi.Conflicto(
                    "No se puede eliminar la tienda porque tiene probadores ocupados");
        }

        repo.eliminarTienda(id);
    }

    // ---------------- PROBADORES ----------------

    public List<Probador> listarProbadores(long tiendaId) {
        exigirTienda(tiendaId);
        return repo.listarProbadores(tiendaId);
    }

    public Probador agregarProbador(long tiendaId) {
        exigirTienda(tiendaId);

        return repo.insertarProbador(
                tiendaId,
                repo.maxNumero(tiendaId) + 1);
    }

    // Ocupar un probador
    public Probador ocupar(long id) {
        Probador p = obtenerProbador(id);

        if (!EstadoServicio.ACTIVO.name().equals(p.estadoServicio())) {
            throw new ErroresApi.Conflicto(
                    "El probador está fuera de servicio");
        }

        if (p.ocupado()) {
            return p;
        }

        Probador actualizado = p.conUso(true, reloj.millis(), p.nota());
        repo.actualizarProbador(actualizado);

        return actualizado;
    }

    // Liberar un probador
    public Probador liberar(long id) {
        Probador p = obtenerProbador(id);

        Probador actualizado = p.conUso(false, null, "");
        repo.actualizarProbador(actualizado);

        return actualizado;
    }

    // Cambiar estado de servicio
    public Probador cambiarServicio(
            long id,
            String estadoTexto,
            String motivo) {

        Probador p = obtenerProbador(id);

        EstadoServicio estado = EstadoServicio.desde(estadoTexto);

        if (estado == null) {
            throw new ErroresApi.Validacion(
                    "Estado de servicio inválido");
        }

        String motivoFinal = "";

        if (estado != EstadoServicio.ACTIVO) {
            motivoFinal = motivo == null ? "" : motivo.trim();

            if (motivoFinal.length() < 3) {
                throw new ErroresApi.Validacion(
                        "Indica el motivo (mínimo 3 caracteres)");
            }

            if (motivoFinal.length() > 100) {
                throw new ErroresApi.Validacion(
                        "El motivo admite máximo 100 caracteres");
            }

            if (p.ocupado()) {
                throw new ErroresApi.Conflicto(
                        "Primero libera el probador (está ocupado)");
            }
        }

        Probador actualizado = p.conServicio(
                estado.name(),
                motivoFinal);

        repo.actualizarProbador(actualizado);

        return actualizado;
    }

    // Guardar nota de un probador
    public Probador guardarNota(long id, String nota) {
        Probador p = obtenerProbador(id);

        String limpia = nota == null ? "" : nota.trim();

        if (limpia.length() > 200) {
            throw new ErroresApi.Validacion(
                    "La nota admite máximo 200 caracteres");
        }

        Probador actualizado = p.conNota(limpia);
        repo.actualizarProbador(actualizado);

        return actualizado;
    }

    // Eliminar un probador
    public void eliminarProbador(long id) {
        Probador p = obtenerProbador(id);

        if (p.ocupado()) {
            throw new ErroresApi.Conflicto(
                    "No se puede eliminar un probador ocupado");
        }

        repo.eliminarProbador(id);
    }

    // ---------------- CONFIGURACIÓN ----------------

    public int tiempoLimite(long tiendaId) {
        exigirTienda(tiendaId);
        return repo.tiempoLimite(tiendaId);
    }

    public int guardarTiempoLimite(long tiendaId, int minutos) {
        if (minutos < 1 || minutos > 120) {
            throw new ErroresApi.Validacion(
                    "El tiempo límite debe estar entre 1 y 120 minutos");
        }

        exigirTienda(tiendaId);
        repo.guardarTiempoLimite(tiendaId, minutos);

        return minutos;
    }

    // ---------------- FILA DE ESPERA ----------------

    public int clientesEsperando(long tiendaId) {
        exigirTienda(tiendaId);
        return repo.clientesEsperando(tiendaId);
    }

    public int cambiarFila(long tiendaId, int delta) {
        exigirTienda(tiendaId);

        int nuevo = Math.max(
                0,
                repo.clientesEsperando(tiendaId) + delta);

        repo.guardarFila(tiendaId, nuevo);

        return nuevo;
    }

    // ---------------- MÉTODOS AUXILIARES ----------------

    private void exigirTienda(long tiendaId) {
        if (repo.buscarTienda(tiendaId).isEmpty()) {
            throw new ErroresApi.NoEncontrado(
                    "Tienda no encontrada");
        }
    }

    private Probador obtenerProbador(long id) {
        return repo.buscarProbador(id)
                .orElseThrow(() ->
                        new ErroresApi.NoEncontrado("Probador no encontrado"));
    }
}
