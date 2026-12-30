package com.qualiapproche.amelioration.repository;
import com.qualiapproche.amelioration.entities.Action;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.UUID;

public interface ActionRepository extends JpaRepository<Action, UUID>, JpaSpecificationExecutor<Action> {
}
