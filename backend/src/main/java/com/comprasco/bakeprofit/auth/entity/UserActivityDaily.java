package com.comprasco.bakeprofit.auth.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Un cliente tuvo actividad en un día (HU-45, RF65). Una fila por cliente y día, en día calendario de
 * America/Bogota. Solo se inserta, a través de {@code UserActivityDailyRepository}: nunca se edita.
 */
@Entity
@Getter
@NoArgsConstructor
@Table(name = "user_activity_daily")
public class UserActivityDaily {

    @EmbeddedId
    private UserActivityDailyId id;
}