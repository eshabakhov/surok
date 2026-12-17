<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
    <xsl:output method="html" encoding="UTF-8" omit-xml-declaration="yes"/>
    <xsl:param name="maintenance"/>
    <xsl:param name="view"/>
    <xsl:template match="/page" name="maintenance-notice">
        <xsl:if test="normalize-space($maintenance) != ''">
            <link rel="stylesheet">
                <xsl:attribute name="href">
                    <xsl:if test="$view='swagger'">..</xsl:if>
                    <xsl:text>/css/maintenance.css</xsl:text>
                </xsl:attribute>
            </link>
            <div class="maintenance-notice" role="note" aria-label="Технические работы">
                <xsl:value-of select="$maintenance"/>
            </div>
        </xsl:if>
    </xsl:template>
</xsl:stylesheet>
