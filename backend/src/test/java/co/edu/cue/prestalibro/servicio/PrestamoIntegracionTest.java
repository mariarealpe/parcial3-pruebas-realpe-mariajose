// Parcial individual: el uso de IA está prohibido por las reglas del curso.
package co.edu.cue.prestalibro.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.cue.prestalibro.modelo.Estudiante;
import co.edu.cue.prestalibro.modelo.Libro;
import co.edu.cue.prestalibro.repositorio.EstudianteRepositorio;
import co.edu.cue.prestalibro.repositorio.LibroRepositorio;
import co.edu.cue.prestalibro.repositorio.PrestamoRepositorio;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.time.LocalDate;

@DataJpaTest
@Import({PrestamoServicio.class, CalculadoraMulta.class})
class PrestamoIntegracionTest {

    @Autowired
    private PrestamoServicio servicio;

    @Autowired
    private EstudianteRepositorio estudiantes;

    @Autowired
    private LibroRepositorio libros;

    @Autowired
    private PrestamoRepositorio prestamos;

    @Test
    void prestarGuardaElPrestamoConFechaLimiteASieteDiasYDescuentaUnEjemplar() {
        Estudiante ana = crearEstudiante("Ana María Gómez");
        Libro tunel = crearLibro("El túnel", 2);

        DetallePrestamo prestamo = servicio.prestar(ana.getId(), tunel.getId(), LocalDate.of(2026, 12, 1));

        assertThat(prestamo.fechaLimite()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(prestamo.estado()).isEqualTo("ACTIVO");
        assertThat(prestamos.findById(prestamo.id())).isPresent();
        assertThat(libros.findById(tunel.getId()).orElseThrow().getEjemplaresDisponibles()).isEqualTo(1);
    }
    // 1.1 Límite de préstamos: el cuarto se rechaza y la base sigue con 3 activos
    @Test
    void noPermiteUnCuartoPrestamo() {
        var estudiante = crearEstudiante("Estudiante Limite");
        var libro = crearLibro("Libro Limite", 5);
        LocalDate fecha = LocalDate.of(2026, 12, 1);

        servicio.prestar(estudiante.getId(), libro.getId(), fecha);
        servicio.prestar(estudiante.getId(), libro.getId(), fecha);
        servicio.prestar(estudiante.getId(), libro.getId(), fecha);

        assertThatThrownBy(() -> servicio.prestar(estudiante.getId(), libro.getId(), fecha))
                .isInstanceOf(OperacionNoPermitidaException.class)
                .hasMessage("El estudiante ya tiene 3 préstamos activos");

        assertThat(prestamos.countByEstudianteIdAndFechaDevolucionIsNull(estudiante.getId()))
                .isEqualTo(3);
    }

    // 1.2 Multa y tope: 3 días de retraso = 3.000; 38 días = 20.000 (tope)
    @Test
    void calculaLaMultaYRespetaElTope() {
        var estudiante = crearEstudiante("Estudiante Multa");
        var libro = crearLibro("Libro Multa", 5);
        LocalDate fecha = LocalDate.of(2026, 12, 1);

        DetallePrestamo p1 = servicio.prestar(estudiante.getId(), libro.getId(), fecha);
        DetallePrestamo p2 = servicio.prestar(estudiante.getId(), libro.getId(), fecha);

        DetallePrestamo devuelto1 = servicio.devolver(p1.id(), LocalDate.of(2026, 12, 11));
        DetallePrestamo devuelto2 = servicio.devolver(p2.id(), LocalDate.of(2027, 1, 15));

        assertThat(devuelto1.multa()).isEqualTo(3000);
        assertThat(devuelto1.estado()).isEqualTo("DEVUELTO");
        assertThat(devuelto2.multa()).isEqualTo(20000);
    }

    // 1.3 Devolver dos veces: la segunda falla y la fecha guardada no cambia
    @Test
    void noPermiteDevolverDosVeces() {
        var estudiante = crearEstudiante("Estudiante Doble");
        var libro = crearLibro("Libro Doble", 2);

        DetallePrestamo p = servicio.prestar(estudiante.getId(), libro.getId(), LocalDate.of(2026, 12, 1));
        servicio.devolver(p.id(), LocalDate.of(2026, 12, 5));

        assertThatThrownBy(() -> servicio.devolver(p.id(), LocalDate.of(2026, 12, 20)))
                .isInstanceOf(OperacionNoPermitidaException.class)
                .hasMessage("El préstamo ya fue devuelto");

        assertThat(prestamos.findById(p.id()).orElseThrow().getFechaDevolucion())
                .isEqualTo(LocalDate.of(2026, 12, 5));
    }

    // 1.4 Caso libre: devolver el mismo día de la fecha límite no genera multa
    @Test
    void devolverElDiaDeLaFechaLimiteNoTieneMulta() {
        var estudiante = crearEstudiante("Estudiante Puntual");
        var libro = crearLibro("Libro Puntual", 1);

        DetallePrestamo p = servicio.prestar(estudiante.getId(), libro.getId(), LocalDate.of(2026, 12, 1));
        DetallePrestamo devuelto = servicio.devolver(p.id(), LocalDate.of(2026, 12, 8));

        assertThat(devuelto.multa()).isEqualTo(0);
        assertThat(devuelto.estado()).isEqualTo("DEVUELTO");
    }

    private Estudiante crearEstudiante(String nombre) {
        return estudiantes.save(new Estudiante("cod-" + nombre, nombre));
    }

    private Libro crearLibro(String titulo, int ejemplares) {
        return libros.save(new Libro("isbn-" + titulo, titulo, "Autor de prueba", ejemplares));
    }
}
