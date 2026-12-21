package com.qualiapproche.planification.surveillance;

import java.time.LocalDate;

public enum FrequenceMesure {
    QUOTIDIENNE {
        @Override
        public LocalDate prochaine(LocalDate date) {
            return date.plusDays(1);
        }
    },
    HEBDOMADAIRE {
        @Override
        public LocalDate prochaine(LocalDate date) {
            return date.plusWeeks(1);
        }
    },
    MENSUELLE {
        @Override
        public LocalDate prochaine(LocalDate date) {
            return date.plusMonths(1);
        }
    },
    TRIMESTRIELLE {
        @Override
        public LocalDate prochaine(LocalDate date) {
            return date.plusMonths(3);
        }
    },
    ANNUELLE {
        @Override
        public LocalDate prochaine(LocalDate date) {
            return date.plusYears(1);
        }
    };

    public abstract LocalDate prochaine(LocalDate date);
}
