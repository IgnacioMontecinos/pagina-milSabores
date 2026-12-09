package com.ferreteria.losmaestros.repository;

import com.ferreteria.losmaestros.domain.EstadoOrden;
import com.ferreteria.losmaestros.domain.Orden;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface OrdenRepository extends JpaRepository<Orden, Long> {

    @EntityGraph(attributePaths = {"detalles", "usuario"})
    List<Orden> findAllByOrderByFechaCreacionDescIdDesc();

    @EntityGraph(attributePaths = {"detalles", "usuario"})
    List<Orden> findByEstadoOrderByFechaCreacionDescIdDesc(EstadoOrden estado);

    @EntityGraph(attributePaths = {"detalles", "usuario"})
    List<Orden> findByUsuarioUsernameOrderByFechaCreacionDescIdDesc(String username);

    @EntityGraph(attributePaths = {"detalles", "usuario"})
    Optional<Orden> findDetalleById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Orden o where o.id = :id")
    Optional<Orden> findByIdForUpdate(@Param("id") Long id);
}
