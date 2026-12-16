<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
    <xsl:import href="federal-common.xsl"/>
    <xsl:include href="user-card.xsl"/>
    <xsl:variable name="base" select="'/admin/users'"/>
    <xsl:output method="html" encoding="UTF-8" doctype-system="about:legacy-compat"/>
    <xsl:param name="view"/>
    <xsl:template match="/">
        <xsl:choose>
            <xsl:when test="/surok/fragment='true'"><xsl:call-template name="results"/></xsl:when>
            <xsl:otherwise><xsl:call-template name="page"/></xsl:otherwise>
        </xsl:choose>
    </xsl:template>
    <xsl:template name="page-title">Пользователи</xsl:template>
    <xsl:template name="styles">
        <link rel="stylesheet" href="/css/school/school.css"/>
        <link rel="stylesheet" href="/css/school/roster.css"/>
    </xsl:template>
    <xsl:template name="scripts">
        <xsl:if test="$view='list'"><script type="module" src="/js/user/users.js"></script></xsl:if>
    </xsl:template>
    <xsl:template name="content">
        <xsl:choose>
            <xsl:when test="$view='profile'"><xsl:apply-templates select="/surok/member" mode="profile"/></xsl:when>
            <xsl:when test="$view='create'"><xsl:call-template name="create"/></xsl:when>
            <xsl:otherwise>
                <div class="page-title-row">
                    <h1>Пользователи</h1>
                    <a class="btn btn-primary" href="/admin/users/create">
                        <svg xmlns="http://www.w3.org/2000/svg" fill="none" stroke="currentColor"
                             width="15" height="15" stroke-width="2" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg>
                        <xsl:text>Добавить пользователя</xsl:text>
                    </a>
                </div>
                <xsl:if test="/surok/created='true'"><p role="status">Пользователь создан.</p></xsl:if>
                <div class="roster-toolbar">
                    <div class="search-wrap">
                        <svg xmlns="http://www.w3.org/2000/svg" fill="none" stroke="currentColor"
                             stroke-width="2" viewBox="0 0 24 24" aria-hidden="true">
                            <circle cx="11" cy="11" r="8"/><path d="m17 17 4 4"/>
                        </svg>
                        <label for="users-search"><input type="search" id="users-search" value="{/surok/search}"
                            placeholder="Поиск по логину" aria-label="Поиск по логину"/></label>
                    </div>
                </div>
                <xsl:call-template name="results"/>
            </xsl:otherwise>
        </xsl:choose>
    </xsl:template>
    <xsl:template name="results">
        <div id="users-results">
            <div class="card-grid">
                <xsl:for-each select="/surok/users/user">
                    <xsl:call-template name="user-card"/>
                </xsl:for-each>
            </div>
            <xsl:if test="not(/surok/users/user)"><p class="empty-state">Пользователи не найдены.</p></xsl:if>
            <xsl:call-template name="pagination">
                <xsl:with-param name="page" select="/surok/users"/>
                <xsl:with-param name="prefix" select="'users'"/>
                <xsl:with-param name="ellipsis" select="'…'"/>
            </xsl:call-template>
        </div>
    </xsl:template>
    <xsl:template match="member" mode="profile">
        <div class="page-title-row">
            <div><h1><xsl:value-of select="username"/></h1><p class="page-subtitle">Профиль пользователя</p></div>
        </div>
        <div class="school-info">
            <div class="info-row">
                <span class="info-label">ID</span><span class="info-value"><xsl:value-of select="@id"/></span>
            </div>
            <div class="info-row">
                <span class="info-label">Глобальная роль</span>
                <span class="info-value"><xsl:choose>
                    <xsl:when test="admin='true'"><span class="badge badge-secondary">Администратор</span></xsl:when>
                    <xsl:otherwise>Не назначена</xsl:otherwise>
                </xsl:choose></span>
            </div>
            <xsl:for-each select="/surok/memberships/membership">
                <div class="info-row">
                    <a class="info-label" href="/schools/{school/@id}"><xsl:value-of select="school/name"/></a>
                    <span class="info-value member-roles">
                        <xsl:for-each select="roles"><xsl:call-template name="positions"/></xsl:for-each>
                    </span>
                </div>
            </xsl:for-each>
            <xsl:if test="not(/surok/memberships/membership)">
                <div class="info-row"><span class="info-label">Школы</span><span class="info-value">Не состоит в школах</span></div>
            </xsl:if>
        </div>
    </xsl:template>
    <xsl:template name="create">
        <div class="page-title-row school-form-heading"><h1>Создать пользователя</h1></div>
        <div class="school-form-wrap">
            <xsl:if test="/surok/message != ''"><p class="error-message" role="alert"><xsl:value-of select="/surok/message"/></p></xsl:if>
            <form method="post" action="/admin/users" class="school-form">
                <xsl:call-template name="csrf-input"/>
                <label class="school-form-field">Логин
                    <input type="text" name="username" minlength="3" required="required" value="{/surok/registration/username}"/>
                </label>
                <label class="school-form-field">Электронная почта
                    <input type="email" name="email" required="required" value="{/surok/registration/email}"/>
                </label>
                <label class="school-form-field">Пароль
                    <input type="password" name="password" autocomplete="new-password" minlength="8" required="required"/>
                </label>
                <label class="school-form-field">Подтвердите пароль
                    <input type="password" name="confirmPassword" autocomplete="new-password" required="required"/>
                </label>
                <div class="school-form-actions"><a class="btn-outline-action" href="/admin/users">Отмена</a><button type="submit" class="btn-primary">Создать пользователя</button></div>
            </form>
        </div>
    </xsl:template>
</xsl:stylesheet>
