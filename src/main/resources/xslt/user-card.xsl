<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
    <xsl:template name="user-card">
        <a class="card-item member-card" href="{$base}/{@id}">
            <span class="card-item-icon" aria-hidden="true">
                <xsl:call-template name="position-icon"/>
            </span>
            <span class="card-item-period">
                <span class="card-item-name"><xsl:value-of select="username"/></span>
                <span class="card-item-period-label member-roles">
                    <xsl:choose>
                        <xsl:when test="$view='list' and not(role)">Пользователь</xsl:when>
                        <xsl:otherwise><xsl:call-template name="positions"/></xsl:otherwise>
                    </xsl:choose>
                </span>
            </span>
        </a>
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
                <xsl:call-template name="position-label"/>
            </span>
        </xsl:for-each>
        <xsl:if test="not(role)">Роли не назначены</xsl:if>
    </xsl:template>
    <xsl:template name="position-label">
        <xsl:choose>
            <xsl:when test="name='ADMIN'">Администратор</xsl:when>
            <xsl:when test="name='DIRECTOR'">Директор</xsl:when>
            <xsl:when test="name='DEPUTY_DIRECTOR'">Завуч</xsl:when>
            <xsl:when test="name='TEACHER'">Педагог</xsl:when>
            <xsl:when test="name='STUDENT'">Ученик</xsl:when>
            <xsl:otherwise><xsl:value-of select="name"/></xsl:otherwise>
        </xsl:choose>
    </xsl:template>
</xsl:stylesheet>
