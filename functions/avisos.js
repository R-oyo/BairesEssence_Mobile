// A quién se le avisa de una reserva nueva (RF-03, CP10): las empresas de las
// experiencias reservadas y el admin. Sin repetidos ni emails vacíos.
function destinatariosAviso(empresas, adminEmail) {
  const emails = [...empresas.map((e) => e?.email), adminEmail]
    .map((e) => (typeof e === "string" ? e.trim().toLowerCase() : ""))
    .filter((e) => e.includes("@"));
  return [...new Set(emails)];
}

module.exports = { destinatariosAviso };
