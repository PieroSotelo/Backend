package pe.edu.vallegrande.losqueensagro.service.support;

import org.springframework.stereotype.Component;

@Component
public class HtmlReportSupport {

    public String text(Object value) {
        return value == null ? "" : value.toString();
    }

    public String escapeHtml(Object value) {
        return text(value).replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public String tableCell(Object value) {
        return tableCell(value, "");
    }

    public String tableCell(Object value, String cssClass) {
        String classAttribute = cssClass == null || cssClass.isBlank()
                ? ""
                : " class=\"" + escapeHtml(cssClass) + "\"";
        return "<td" + classAttribute + ">" + escapeHtml(value) + "</td>";
    }
}
