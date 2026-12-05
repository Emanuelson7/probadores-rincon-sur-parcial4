
package cl.duoc.fitflow.tiendas.controller;

import cl.duoc.fitflow.tiendas.dto.ActualizarTiendaRequest;
import cl.duoc.fitflow.tiendas.dto.ConfiguracionDto;
import cl.duoc.fitflow.tiendas.dto.CrearTiendaRequest;
import cl.duoc.fitflow.tiendas.dto.FilaDeltaRequest;
import cl.duoc.fitflow.tiendas.dto.FilaDto;
import cl.duoc.fitflow.tiendas.dto.Mensaje;
import cl.duoc.fitflow.tiendas.model.Probador;
import cl.duoc.fitflow.tiendas.model.Tienda;
import cl.duoc.fitflow.tiendas.model.TiendaResumen;
import cl.duoc.fitflow.tiendas.service.TiendaService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tiendas")
public class TiendaController {

    private final TiendaService servicio;

    public TiendaController(TiendaService servicio) {
        this.servicio = servicio;
    }

    // LISTAR TIENDAS
    @GetMapping
    public List<TiendaResumen> listar() {
        return servicio.listarTiendas();
    }

    // CONSULTAR UNA TIENDA
    @GetMapping("/{id}")
    public Tienda consultar(@PathVariable long id) {
        return servicio.obtenerTienda(id);
    }

    // CREAR TIENDA
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TiendaResumen crear(
            @RequestBody CrearTiendaRequest peticion) {

        return servicio.crearTienda(
                peticion.nombre(),
                peticion.cantidadProbadores()
        );
    }

    // MODIFICAR TIENDA
    @PutMapping("/{id}")
    public Tienda modificar(
            @PathVariable long id,
            @RequestBody ActualizarTiendaRequest peticion) {

        return servicio.actualizarTienda(
                id,
                peticion.nombre()
        );
    }

    // ELIMINAR TIENDA
    @DeleteMapping("/{id}")
    public Mensaje eliminar(@PathVariable long id) {
        servicio.eliminarTienda(id);
        return new Mensaje("Tienda eliminada correctamente");
    }

    // LISTAR PROBADORES
    @GetMapping("/{id}/probadores")
    public List<Probador> probadores(@PathVariable long id) {
        return servicio.listarProbadores(id);
    }

    // AGREGAR PROBADOR
    @PostMapping("/{id}/probadores")
    @ResponseStatus(HttpStatus.CREATED)
    public Probador agregarProbador(@PathVariable long id) {
        return servicio.agregarProbador(id);
    }

    // CONSULTAR CONFIGURACIÓN
    @GetMapping("/{id}/configuracion")
    public ConfiguracionDto configuracion(@PathVariable long id) {
        return new ConfiguracionDto(
                servicio.tiempoLimite(id)
        );
    }

    // MODIFICAR CONFIGURACIÓN
    @PutMapping("/{id}/configuracion")
    public ConfiguracionDto guardarConfiguracion(
            @PathVariable long id,
            @RequestBody ConfiguracionDto peticion) {

        return new ConfiguracionDto(
                servicio.guardarTiempoLimite(
                        id,
                        peticion.tiempoLimiteMin()
                )
        );
    }

    // CONSULTAR FILA
    @GetMapping("/{id}/fila")
    public FilaDto fila(@PathVariable long id) {
        return new FilaDto(
                servicio.clientesEsperando(id)
        );
    }

    // MODIFICAR FILA
    @PostMapping("/{id}/fila")
    public FilaDto cambiarFila(
            @PathVariable long id,
            @RequestBody FilaDeltaRequest peticion) {

        return new FilaDto(
                servicio.cambiarFila(
                        id,
                        peticion.delta()
                )
        );
    }

    // COMPROBAR SERVICIO
    @GetMapping("/ping")
    public Mensaje ping() {
        return new Mensaje("tiendas-service ok");
    }
}
