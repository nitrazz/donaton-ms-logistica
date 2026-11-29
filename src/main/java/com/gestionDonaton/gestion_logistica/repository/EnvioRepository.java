
package com.gestionDonaton.gestion_logistica.repository;

import com.gestionDonaton.gestion_logistica.entity.Envio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnvioRepository extends JpaRepository<Envio, Long> {

    List<Envio> findByEstado(String estado);

    boolean existsByDonacionId(Long donacionId);

    Optional<Envio> findFirstByDonacionIdOrderByIdAsc(Long donacionId);
}
