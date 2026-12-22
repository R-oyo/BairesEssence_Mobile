// A quién se le avisa de una reserva nueva (RF-03, CP10): las empresas de las
// experiencias reservadas y el admin. Sin repetidos ni emails vacíos.
function destinatariosAviso(empresas, adminEmail) {
  const emails = [...empresas.map((e) => e?.email), adminEmail]
    .map((e) => (typeof e === "string" ? e.trim().toLowerCase() : ""))
    .filter((e) => e.includes("@"));
  return [...new Set(emails)];
}

// Datos del email que avisa un cambio de estado, o null si no hay que avisar:
// solo cuando pasa a confirmada o cancelada, y no si la canceló el propio turista.
function avisoDeEstado(antes, despues) {
  if (!antes || !despues || antes.estado === despues.estado || !despues.email) return null;
  if (!["confirmada", "cancelada"].includes(despues.estado)) return null;
  if (despues.motivoCancelacion === "Cancelada por el usuario") return null;
  return {
    email: despues.email,
    fullname: despues.fullname || "",
    servicios: (despues.servicios || []).map((s) => s?.title).filter(Boolean).join(", "),
    estado: despues.estado,
    motivo: despues.motivoCancelacion || "",
  };
}

module.exports = { destinatariosAviso, avisoDeEstado };
