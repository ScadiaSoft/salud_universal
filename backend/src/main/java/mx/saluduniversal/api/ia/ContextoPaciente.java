package mx.saluduniversal.api.ia;

/** Datos del expediente que se comparten con el asistente para contextualizar la entrevista. */
public record ContextoPaciente(String primerNombre, Integer edad, String sexo, String antecedentes,
                               String alergias, String medicamentos) {

    public String descripcion() {
        StringBuilder sb = new StringBuilder("Paciente");
        if (sexo != null && !sexo.isBlank()) sb.append(" ").append(sexo.toLowerCase());
        if (edad != null) sb.append(" de ").append(edad).append(" años");
        return sb.toString();
    }

    public String paraPrompt() {
        return """
                %s.
                Antecedentes: %s
                Alergias: %s
                Medicamentos actuales: %s""".formatted(descripcion(), vacio(antecedentes), vacio(alergias),
                vacio(medicamentos));
    }

    private static String vacio(String s) {
        return s == null || s.isBlank() ? "no registrados" : s;
    }
}
