package io.github.quezka.herald.domain

/**
 * free text -> `CallRequest`
 * e.g. `chiama mamma, dille che arrivo tardi` -> to=`mamma` goal=`dille che arrivo tardi`
 * no verb match -> to = "" ; goal = whole text
 */
object RequestParser {

    private val pattern = Regex(
        "^\\s*(?:chiama(?:mi)?|telefona(?:\\s+a)?|call|phone|ring)\\s+(.+?)\\s*(?:[,:;]|\\s+(?:e|and|per|to)\\s+)\\s*(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val onlyContact = Regex("^\\s*(?:chiama|telefona(?:\\s+a)?|call|phone|ring)\\s+(.+?)\\s*$", RegexOption.IGNORE_CASE)

    fun parse(text: String): CallRequest {
        pattern.find(text)?.let { m -> return CallRequest(m.groupValues[1].trim(), m.groupValues[2].trim()) }
        onlyContact.find(text)?.let { m -> return CallRequest(m.groupValues[1].trim(), "") }
        return CallRequest("", text.trim())
    }
}
