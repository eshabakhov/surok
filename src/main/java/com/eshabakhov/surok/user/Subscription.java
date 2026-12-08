/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Printable;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * A personal user's subscription to Surok.
 *
 * <p>Represents one subscription row and exposes behavioral methods
 * rather than getters. Corporate users never have a subscription.</p>
 * Usage example:
 * <pre>
 * final Subscription sub = subscriptions.subscription(userId);
 * if (sub.expired()) {
 *     subscriptions.downgrade(userId);
 * }
 * </pre>
 *
 * @since 0.0.1
 */
public interface Subscription extends Printable {

    /**
     * The subscription plan currently in effect.
     *
     * @return Current plan
     */
    Plan plan();

    /**
     * The date and time when the subscription expires.
     * Returns {@link OffsetDateTime#MAX} for perpetual (BASIC_MAKER) plans.
     *
     * @return Expiry instant, never null
     */
    OffsetDateTime expiry();

    /**
     * Whether this subscription is currently valid (not yet expired).
     *
     * @return True if active
     */
    boolean valid();

    /**
     * Subscription plans available to personal (non-corporate) users.
     *
     * <p>Corporate users (TEACHER, DIRECTOR, DEPUTY_DIRECTOR, STUDENT)
     * belong to a school and receive their roles through the school
     * administrator - they never use subscriptions.</p>
     *
     * <p>The roles each plan grants are stored in {@code subscription_plan_roles}.
     * Changing a plan's role set requires only a database update, no code change.</p>
     *
     * @since 0.0.1
     */
    enum Plan {

        /** Free perpetual plan assigned to every new personal user. */
        BASIC(
            "Базовый",
            "Бесплатно",
            null,
            String.format(
                "%s%n%s%n%s",
                "Просмотр расписания школы",
                "Доступ к учебному плану классов",
                "До 1 расписания"
            )
        ),

        /** Paid plan with editing capabilities. */
        ADVANCED(
            "Продвинутый",
            "0 ₽ / месяц",
            0,
            String.format(
                "%s%n%s%n%s%n%s%n%s",
                "Всё из Базового",
                "Создание и редактирование расписаний",
                "Управление учебным планом классов",
                "До 5 расписаний",
                "Экспорт в PDF (скоро)"
            )
        ),

        /** Full-access plan with extended schedule limits. */
        PRO(
            "Профессиональный",
            "0 ₽ / месяц",
            0,
            String.format(
                "%s%n%s%n%s%n%s%n%s%n%s",
                "Всё из Продвинутого",
                "Неограниченное количество расписаний",
                "Расширенное управление учебным планом",
                "Будущие инструменты отчётности",
                "Приоритетная поддержка",
                "API-доступ (скоро)"
            )
        ),

        /** Read-only plan for teachers and parents. */
        VIEWER(
            "Просмотрщик",
            "0 ₽ / месяц",
            0,
            String.format(
                "%s%n%s%n%s",
                "Просмотр готового расписания",
                "Фильтрация по классу и учителю",
                "Уведомления об изменениях (скоро)"
            )
        );

        /** Label. */
        private final String lbl;

        /** Price. */
        private final String prc;

        /** Monthly. */
        private final Integer mnth;

        /** Features. */
        private final String feats;

        Plan(
            final String label,
            final String price,
            final Integer monthly,
            final String features
        ) {
            this.lbl = label;
            this.prc = price;
            this.mnth = monthly;
            this.feats = features;
        }

        /**
         * Human-readable plan name for UI display.
         *
         * @return Display label
         */
        public String label() {
            return this.lbl;
        }

        /**
         * Formatted price string for UI display.
         *
         * @return Price label
         */
        public String price() {
            return this.prc;
        }

        /**
         * Monthly price in rubles, or null for free plans.
         *
         * @return Monthly price or null
         */
        public Integer monthly() {
            return this.mnth;
        }

        /**
         * Feature list for UI display.
         *
         * @return Feature descriptions
         */
        public List<String> features() {
            return this.feats.lines().toList();
        }

        /**
         * Whether this plan is free (no expiry needed).
         *
         * @return True for BASIC
         */
        public boolean free() {
            return this.mnth == null;
        }
    }
}
