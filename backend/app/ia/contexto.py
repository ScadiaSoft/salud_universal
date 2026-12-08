"""Datos del expediente que se comparten con el asistente."""
from __future__ import annotations

from dataclasses import dataclass
from typing import Optional


@dataclass(frozen=True)
class ContextoPaciente:
    primer_nombre: str
    edad: Optional[int]
    sexo: Optional[str]
    antecedentes: Optional[str]
    alergias: Optional[str]
    medicamentos: Optional[str]

    def descripcion(self) -> str:
        texto = "Paciente"
        if self.sexo:
            texto += f" {self.sexo.lower()}"
        if self.edad is not None:
            texto += f" de {self.edad} años"
        return texto

    def para_prompt(self) -> str:
        vacio = lambda s: s if s and s.strip() else "no registrados"  # noqa: E731
        return (
            f"{self.descripcion()}.\n"
            f"Antecedentes: {vacio(self.antecedentes)}\n"
            f"Alergias: {vacio(self.alergias)}\n"
            f"Medicamentos actuales: {vacio(self.medicamentos)}"
        )
