<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
    <xsl:import href="school-common.xsl"/>
    <xsl:output method="html" encoding="UTF-8" omit-xml-declaration="yes"
                doctype-system="about:legacy-compat"/>
    <xsl:param name="view"/>
    <xsl:variable name="base" select="concat($school-path, '/users')"/>
    <xsl:template match="/">
        <xsl:choose>
            <xsl:when test="$view='create' and /surok/results='true'"><xsl:call-template name="candidates"/></xsl:when>
            <xsl:when test="/surok/fragment='true'"><xsl:call-template name="results"/></xsl:when>
            <xsl:otherwise><xsl:call-template name="page"/></xsl:otherwise>
        </xsl:choose>
    </xsl:template>
    <xsl:template name="scripts">
        <xsl:if test="$view='create'"><script type="module" src="/js/school/enrollment.js"></script></xsl:if>
        <xsl:if test="$view!='profile' and $view!='create'">
            <script type="module" src="/js/school/roster.js"></script>
        </xsl:if>
    </xsl:template>
    <xsl:variable name="heading">
        <xsl:choose>
            <xsl:when test="$view='profile'"><xsl:value-of select="/surok/member/username"/></xsl:when>
            <xsl:when test="$view='create'">Добавить в состав</xsl:when>
            <xsl:when test="$view='TEACHER'">Педагоги</xsl:when>
            <xsl:when test="$view='STUDENT'">Ученики</xsl:when>
            <xsl:when test="$view='DIRECTOR'">Директор</xsl:when>
            <xsl:when test="$view='DEPUTY_DIRECTOR'">Завучи</xsl:when>
            <xsl:otherwise>Состав</xsl:otherwise>
        </xsl:choose>
    </xsl:variable>
    <xsl:template name="styles">
        <link rel="stylesheet" href="/css/school/school.css"/>
        <link rel="stylesheet" href="/css/school/roster.css"/>
    </xsl:template>
    <xsl:template name="page-title"><xsl:value-of select="concat($heading, ' — ', $school/name)"/></xsl:template>
    <xsl:template name="content">
        <xsl:choose>
            <xsl:when test="$view='profile'">
                <xsl:apply-templates select="/surok/member" mode="profile"/>
            </xsl:when>
            <xsl:when test="$view='create'"><xsl:call-template name="enrollment"/></xsl:when>
            <xsl:otherwise><xsl:call-template name="roster"/></xsl:otherwise>
        </xsl:choose>
    </xsl:template>
    <xsl:template name="enrollment">
        <div class="page-title-row school-form-heading"><h1><xsl:value-of select="$heading"/></h1></div>
        <div class="school-form-wrap">
            <form id="enrollment-search" method="get" action="{$base}/create" class="school-form">
                <label class="school-form-field" for="roster-search-login">Логин или полный адрес электронной почты
                    <input id="roster-search-login" name="q" type="search" required="required"
                           autofocus="autofocus" value="{/surok/search}"/>
                </label>
                <div class="school-form-actions">
                    <a href="{$base}" class="btn-outline-action">К составу</a>
                    <noscript><button class="btn-primary" type="submit">Найти</button></noscript>
                </div>
            </form>
            <p id="enrollment-error" class="error-message" role="alert" hidden="hidden"></p>
            <xsl:call-template name="candidates"/>
        </div>
    </xsl:template>
    <xsl:template name="candidates">
        <div id="enrollment-results" aria-live="polite">
            <xsl:for-each select="/surok/candidate">
                <div class="enrollment-row">
                    <span><xsl:value-of select="username"/></span>
                    <xsl:choose>
                        <xsl:when test="@enrolled='true'">
                            <button type="button" class="btn btn-outline-custom" data-remove="{$base}/{@id}"
                                    aria-label="Исключить {username} из состава" title="Исключить из состава">−</button>
                        </xsl:when>
                        <xsl:otherwise>
                            <form method="post" action="{$base}" data-member="{$base}/{@id}">
                                <xsl:call-template name="csrf-input"/>
                                <input type="hidden" name="login" value="{username}"/>
                                <select name="role" required="required" aria-label="Роль в школе для {username}">
                                    <option value="">Выберите роль</option>
                                    <option value="DIRECTOR">Директор</option>
                                    <option value="DEPUTY_DIRECTOR">Завуч</option>
                                    <option value="TEACHER">Педагог</option>
                                    <option value="STUDENT">Ученик</option>
                                </select>
                                <button type="submit" class="btn btn-primary" aria-label="Добавить {username} в состав"
                                        title="Добавить в состав">+</button>
                            </form>
                        </xsl:otherwise>
                    </xsl:choose>
                </div>
            </xsl:for-each>
            <xsl:if test="not(/surok/candidate) and (/surok/search != '' or /surok/unknown = 'true')">
                <p class="empty-state" role="status">Учётная запись не найдена. Проверьте логин или электронную почту.</p>
            </xsl:if>
        </div>
    </xsl:template>
    <xsl:template name="roster">
        <div class="page-title-row">
            <h1><xsl:value-of select="$heading"/></h1>
            <xsl:if test="/surok/enroll = 'true'">
                <a class="btn btn-primary" href="{$base}/create">
                    <svg xmlns="http://www.w3.org/2000/svg" width="15" height="15" fill="none"
                         stroke="currentColor" stroke-width="2" viewBox="0 0 24 24" aria-hidden="true">
                        <path d="M12 5v14M5 12h14"/>
                    </svg>
                    <xsl:text>Добавить в состав</xsl:text>
                </a>
            </xsl:if>
        </div>
        <div class="roster-toolbar">
            <div class="search-wrap">
                <svg xmlns="http://www.w3.org/2000/svg" fill="none" stroke="currentColor"
                     stroke-width="2" viewBox="0 0 24 24" aria-hidden="true">
                    <circle cx="11" cy="11" r="8"/>
                    <line x1="21" x2="16.65" y1="21" y2="16.65"/>
                </svg>
                <label>
                    <input id="roster-search" type="search" aria-label="Поиск по логину"
                           placeholder="Поиск по логину…" value="{/surok/search}"/>
                </label>
            </div>
            <nav class="roster-navigation" aria-label="Фильтр по роли">
                <xsl:call-template name="roster-link">
                    <xsl:with-param name="role" select="''"/>
                    <xsl:with-param name="label" select="'Все'"/>
                </xsl:call-template>
                <xsl:call-template name="roster-link">
                    <xsl:with-param name="role" select="'DIRECTOR'"/>
                    <xsl:with-param name="label" select="'Директор'"/>
                </xsl:call-template>
                <xsl:call-template name="roster-link">
                    <xsl:with-param name="role" select="'DEPUTY_DIRECTOR'"/>
                    <xsl:with-param name="label" select="'Завучи'"/>
                </xsl:call-template>
                <xsl:call-template name="roster-link">
                    <xsl:with-param name="role" select="'TEACHER'"/>
                    <xsl:with-param name="label" select="'Педагоги'"/>
                </xsl:call-template>
                <xsl:call-template name="roster-link">
                    <xsl:with-param name="role" select="'STUDENT'"/>
                    <xsl:with-param name="label" select="'Ученики'"/>
                </xsl:call-template>
            </nav>
        </div>
        <xsl:call-template name="results"/>
    </xsl:template>
    <xsl:template name="results">
        <div id="roster-results">
            <div class="card-grid">
                <xsl:for-each select="/surok/users/user">
                    <a class="card-item member-card" href="{$base}/{@id}">
                        <span class="card-item-icon" aria-hidden="true">
                            <xsl:call-template name="position-icon"/>
                        </span>
                        <span class="card-item-period">
                            <span class="card-item-name"><xsl:value-of select="username"/></span>
                            <span class="card-item-period-label member-roles"><xsl:call-template name="positions"/></span>
                        </span>
                    </a>
                </xsl:for-each>
            </div>
            <xsl:if test="not(/surok/users/user)"><div class="empty-state">Никого не найдено.</div></xsl:if>
            <xsl:call-template name="pagination">
                <xsl:with-param name="page" select="/surok/users"/>
                <xsl:with-param name="prefix" select="'roster'"/>
                <xsl:with-param name="ellipsis" select="'…'"/>
            </xsl:call-template>
        </div>
    </xsl:template>
    <xsl:template match="member" mode="profile">
        <div class="page-title-row">
            <div><h1><xsl:value-of select="username"/></h1><p class="page-subtitle">Профиль в школе</p></div>
        </div>
        <div class="school-info">
            <div class="info-row">
                <span class="info-label">Школа</span>
                <a class="info-value" href="{$school-path}"><xsl:value-of select="$school/name"/></a>
            </div>
            <div class="info-row">
                <span class="info-label">Роли в школе</span>
                <span class="info-value member-roles"><xsl:call-template name="positions"/></span>
            </div>
        </div>
    </xsl:template>
    <xsl:template name="position-icon">
        <svg xmlns="http://www.w3.org/2000/svg" fill="none" stroke="currentColor"
             stroke-width="2" viewBox="0 0 24 24">
            <xsl:choose>
                <xsl:when test="$view='STUDENT' or ($view='' and role/name='STUDENT')">
                    <path d="m2 9 10-5 10 5-10 5-10-5Zm4 2v5c3 3 9 3 12 0v-5"/>
                </xsl:when>
                <xsl:when test="$view='TEACHER' or ($view='' and role/name='TEACHER')">
                    <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/>
                    <circle cx="9" cy="7" r="4"/>
                    <path d="M23 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75"/>
                </xsl:when>
                <xsl:when test="not(role)">
                    <circle cx="12" cy="7" r="4"/>
                    <path d="M4 21v-2a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v2"/>
                </xsl:when>
                <xsl:otherwise>
                    <rect x="3" y="7" width="18" height="14" rx="2"/>
                    <path d="M8 7V5a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2M3 12h18"/>
                </xsl:otherwise>
            </xsl:choose>
        </svg>
    </xsl:template>
    <xsl:template name="positions">
        <xsl:for-each select="role">
            <span class="badge badge-secondary">
                <xsl:choose>
                    <xsl:when test="name='DIRECTOR'">Директор</xsl:when>
                    <xsl:when test="name='DEPUTY_DIRECTOR'">Завуч</xsl:when>
                    <xsl:when test="name='TEACHER'">Педагог</xsl:when>
                    <xsl:when test="name='STUDENT'">Ученик</xsl:when>
                    <xsl:otherwise><xsl:value-of select="name"/></xsl:otherwise>
                </xsl:choose>
            </span>
        </xsl:for-each>
        <xsl:if test="not(role)">Роли не назначены</xsl:if>
    </xsl:template>
    <xsl:template name="roster-link">
        <xsl:param name="role"/>
        <xsl:param name="label"/>
        <a data-roster-role="{$role}">
            <xsl:attribute name="href">
                <xsl:value-of select="$base"/>
                <xsl:if test="$role != ''"><xsl:value-of select="concat('?role=', $role)"/></xsl:if>
            </xsl:attribute>
            <xsl:choose>
                <xsl:when test="$role=$view">
                    <xsl:attribute name="class">btn btn-primary</xsl:attribute>
                    <xsl:attribute name="aria-current">true</xsl:attribute>
                </xsl:when>
                <xsl:otherwise>
                    <xsl:attribute name="class">btn btn-outline-custom</xsl:attribute>
                </xsl:otherwise>
            </xsl:choose>
            <xsl:value-of select="$label"/>
        </a>
    </xsl:template>
</xsl:stylesheet>
