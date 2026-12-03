# language: es
@US30 @EP01
Característica: Gestionar los dominios de correo habilitados
  Como administrador de estacionamientos, quiero gestionar los dominios de correo institucional habilitados para mi universidad para controlar quién puede registrarse en Quadrapp.

  Escenario: Escenario 1: Agregar un dominio.
    Dado que el administrador pertenece a una institución registrada
    Cuando agrega un dominio de correo institucional
    Entonces el sistema lo habilita para el registro de nuevos usuarios de esa institución.

  Escenario: Escenario 2: Retirar un dominio.
    Dado que un dominio deja de pertenecer a la institución
    Cuando el administrador lo retira
    Entonces el sistema impide nuevos registros con ese dominio y conserva las cuentas ya verificadas.

  Escenario: Escenario 3: Dominio en uso por otra institución.
    Dado que el dominio ya está habilitado para otra institución
    Cuando el administrador intenta agregarlo
    Entonces el sistema rechaza la solicitud e informa el conflicto.
