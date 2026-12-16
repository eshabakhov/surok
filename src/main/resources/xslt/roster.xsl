<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
    <xsl:import href="school-common.xsl"/>
    <xsl:output method="html" encoding="UTF-8" omit-xml-declaration="yes"
                doctype-system="about:legacy-compat"/>
    <xsl:param name="view"/>
    <xsl:variable name="base" select="concat($school-path, '/users')"/>
    <xsl:template match="/"><xsl:call-template name="page"/></xsl:template>
    <xsl:template name="page-title"><xsl:value-of select="/surok/member/username"/></xsl:template>
    <xsl:template name="styles"><link rel="stylesheet" href="/css/school/school.css"/></xsl:template>
    <xsl:template name="content"><xsl:apply-templates select="/surok/member" mode="profile"/></xsl:template>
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
</xsl:stylesheet>
