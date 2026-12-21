package com.hat.apbasesmod.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Los libros de ayuda de todos los menús. Cada uno tiene su texto normal y su versión flaite,
 * que solo ven los jugadores que activaron el easter egg (ver SecretMode).
 * Cada renglón del texto es un renglón de la descripción del ítem: conviene no pasar de 48 caracteres.
 */
public enum Manual {
    /** Menú principal. */
    INFO("¿Qué puedes hacer aquí?", """
            • Banco: guardar y retirar tus monedas, y
              ver cuándo se cobra el impuesto.
            • Eventos: ver el calendario e inscribirte.
            • Facciones: ver todas las del servidor,
              crear la tuya o administrarla.
            • Tu cabeza, abajo: un resumen de tu perfil.

            Haz clic en un ícono para entrar.""",
            "¿Qué onda, hermanito? ¿Andai perdío?", """
            • Banco: pa guardar las lucas, po weón,
              antes que te las choreen.
            • Eventos: pa cachar cuándo hay carrete
              y anotarte, aweonao.
            • Facciones: pa sapear a los otros piños
              o armar el tuyo, conchetumare.
            • Tu cabezota, abajo: ahí salen tus weas.

            Hácele clic a una wea y entrai, po ql."""),

    /** Banco. */
    BANK("¿Cómo funciona el banco?", """
            • Tu saldo: haz clic para verlo en monedas
              de oro, plata y cobre.
            • Depositar: guarda monedas de tu inventario.
            • Retirar: pasa monedas a tu inventario.
            • Impuesto: cuánto se cobra y cuándo.

            El dinero del banco no se pierde al morir.""",
            "El banco, po weón", """
            • Tu saldo: hácele clic y cachai cuántas
              lucas tení, pobre culiao.
            • Depositar: guarda la plata, po longi.
            • Retirar: saca las lucas pa puro gastar.
            • Impuesto: lo que te cagan estos ladrones
              conchesumadre, y cuándo.

            Si te echan, la plata del banco no se
            pierde. La que andai trayendo, cagaste."""),

    /** Depositar. */
    DEPOSIT("¿Cómo deposito?", """
            • Elige un monto para guardarlo en el banco.
            • En gris: no te alcanzan las monedas.
            • Si no tienes el monto justo, se te
              devuelve el vuelto.
            • El cofre deposita todas tus monedas.""",
            "Suelta las lucas, po", """
            • Elige cuánta plata vai a guardar, weón.
            • Si está gris, no te alcanza, pato culiao.
            • Si pagai con una moneda grande, te dan
              el vuelto. Acá no te cagan, hermanito.
            • El cofre guarda toa la wea de una."""),

    /** Retirar. */
    WITHDRAW("¿Cómo retiro?", """
            • Elige un monto para recibirlo en monedas.
            • En gris: no te alcanza el saldo.
            • El cofre retira todo tu saldo.
            • Solo recibes lo que entra en tu
              inventario; el resto sigue en el banco.""",
            "¿Vai a sacar plata, ricachón?", """
            • Elige cuántas lucas querí, po weón.
            • Si está gris, andai más pato que la chucha.
            • El cofre te pasa toa la plata.
            • Si andai con los bolsillos llenos de
              weas, el resto se quea en el banco."""),

    /** Calendario de eventos. */
    CALENDAR("¿Cómo leo el calendario?", """
            • Cada fila es una semana, de lunes a domingo.
            • El número del ícono es el día del mes.
            • Vidrio celeste: hoy.
            • Libro: día con eventos. Haz clic para verlos.
            • Libro brillante: evento en curso, o de hoy.
            • Flechas: cambiar de mes.

            Si el mes es muy largo, sus últimos días
            aparecen en la primera fila.""",
            "El calendario, po aweonao", """
            • Cada fila es una semana, de lunes a
              domingo. ¿No fuiste al colegio, weón?
            • El numerito es el día, po perkin.
            • El vidrio celeste es hoy, saco e wea.
            • El libro es que hay evento. Hácele clic.
            • Si brilla, la wea está prendía o es hoy.
            • Las flechas cambian el mes, po ql.

            Si el mes es más largo que la chucha, los
            últimos días salen en la primera fila."""),

    /** Lista de eventos. */
    EVENT_LIST("¿Qué puedes hacer aquí?", """
            • Pasar el mouse por un evento: ver su fecha,
              su estado y cuántos inscritos tiene.
            • Hacer clic: abrir su ficha para ver los
              premios e inscribirte.""",
            "Los eventos, hermanito", """
            • Pasa el mouse y cachai cuándo es la wea
              y cuántos culiaos se anotaron.
            • Hácele clic pa ver los premios y
              anotarte, po longi."""),

    /** Ficha de un evento. */
    EVENT_DETAIL("¿Qué puedes hacer aquí?", """
            • Ver la descripción, el premio, la fecha
              y la duración del evento.
            • Ver quiénes participan.
            • Inscribirte o desinscribirte con el botón
              de abajo, al centro.

            Si el evento ya terminó, no puedes inscribirte.""",
            "¿Vai a jugar o no, weón?", """
            • Cachai de qué se trata la wea, qué te
              ganai, cuándo es y cuánto dura.
            • Sapeai qué culiaos van a ir.
            • El botón de abajo es pa anotarte, o pa
              arrugar si te dio julepe, cagón.

            Si la wea ya terminó, cagaste, po perkin."""),

    /** Lista de facciones. */
    FACTIONS("¿Qué puedes hacer aquí?", """
            • Ver todas las facciones del servidor.
            • Pasar el mouse por una: ver sus integrantes.
            • Hacer clic en una: ver su descripción,
              ubicación e integrantes.

            Con el botón de abajo, al centro:
            • Sin facción: crear una o aceptar
              una invitación.
            • Con facción: abrir la tuya.

            Si eres el dueño, desde tu facción puedes
            invitar jugadores, cambiar el estandarte,
            la descripción y la ubicación, o disolverla.
            Si eres miembro, puedes salir de ella.""",
            "¿Qué chucha se hace acá, hermanito?", """
            • Sapear toas las facciones del server, po weón.
            • Pasa el mouse por una y cachai al toque
              qué culiaos andan metíos ahí.
            • Hácele clic, po aweonao, y te sale la
              descripción, dónde viven y toa la wea.

            El botón de abajo, al medio, conchetumare:
            • ¿Andai solo, perkin? Ármate una facción
              o acepta la invitación, no seai longi.
            • ¿Ya tení tu piño? Ahí lo abrí, po ql.

            Si soi el jefe, el vio de la wea, podí
            invitar a los cabros, cambiar el trapo,
            la descripción y la ubicación, o mandar
            toa la wea a la chucha.
            Si soi un simple soldao, te podí virar
            cuando querai, saco e wea."""),

    /** Ficha de una facción. */
    FACTION_DETAIL("¿Qué puedes hacer aquí?", """
            • Ver la descripción, la ubicación y los
              integrantes de la facción.

            Si eres el dueño, con los botones de abajo:
            • Fijar la ubicación donde estás.
            • Cambiar la descripción o el estandarte.
            • Invitar jugadores.
            • Disolver la facción (Shift + clic).

            Si eres miembro, puedes salir de ella.""",
            "El piño, po weón", """
            • Cachai de qué va el piño, dónde viven
              y qué culiaos andan metíos.

            Si soi el jefe, abajo podí:
            • Marcar dónde está la guarida.
            • Cambiar la descripción o el trapo.
            • Invitar a los cabros.
            • Mandar toa la wea a la chucha
              (Shift + clic, no la vai a cagar).

            Si soi soldao, te podí virar cuando querai."""),

    /** Administración. */
    ADMIN("¿Qué puedes administrar?", """
            • Banco e impuesto: porcentaje, frecuencia
              y fecha del cobro.
            • Eventos: crearlos, editarlos, iniciarlos
              y entregar premios.
            • Facciones: editar cualquiera, expulsar
              miembros o disolverla.
            • Jugadores: raza y Favores del arquitecto.

            Los cambios los ven todos los jugadores.""",
            "Ya, po jefe culiao, mandai voh", """
            • Banco e impuesto: elegí cuánto le vai a
              robar a estos pobres weones.
            • Eventos: arma la wea, préndela y reparte
              los premios, no seai cagao.
            • Facciones: métete en el piño de cualquiera
              y échalo a la chucha.
            • Jugadores: ponle raza y favores a cada
              culiao.

            Toos cachan lo que cambiai, no la caguí."""),

    /** Impuesto. */
    ADMIN_TAX("¿Cómo configuro el impuesto?", """
            • Fila 2: porcentaje del saldo que se cobra.
              Con 0% no hay impuesto.
            • Fila 3: cada cuántos días se cobra, y la
              fecha del próximo cobro.
            • Reloj: próximo cobro = ahora + intervalo.
            • Yunque: cobrar ahora (Shift + clic).

            También se cobra a los desconectados.""",
            "Pa cagarte a la gente, po", """
            • Fila 2: cuánto les vai a chorear.
              Con 0% no les robai na, santurrón.
            • Fila 3: cada cuántos días pasai a cobrar
              y cuándo toca la próxima.
            • El reloj parte la cuenta de nuevo, weón.
            • El yunque cobra altiro (Shift + clic).

            Al que está desconectao también lo cagai."""),

    /** Eventos (admin). */
    ADMIN_EVENT_LIST("¿Qué puedes hacer aquí?", """
            • Hacer clic en un evento: editarlo.
            • Esmeralda: crear un evento nuevo.

            Un evento nuevo empieza inactivo y sin fecha:
            los jugadores no lo ven hasta que le pongas
            fecha o lo inicies.""",
            "Arma la wea, po jefe", """
            • Hácele clic a un evento pa meterle mano.
            • La esmeralda es pa armar uno nuevo.

            Recién hecho no lo cacha nadie, po weón:
            ponle fecha o préndelo, no seai aweonao."""),

    /** Editar evento. */
    ADMIN_EVENT("¿Cómo edito el evento?", """
            • Ícono de arriba: Shift + clic con un ítem
              en la mano para usarlo.
            • Fila 2: título, descripción, premios,
              e iniciar o detener el evento.
            • Fila 3: fecha y hora de inicio.
            • Fila 4: duración.
            • Fila 5: inscritos y entrega de premios.
            • TNT: borrar el evento (Shift + clic).

            La fecha solo informa: el evento se inicia y
            se detiene a mano.""",
            "Tunea el evento, po weón", """
            • Ícono de arriba: agarra una wea en la mano
              y dale Shift + clic.
            • Fila 2: título, descripción, premios, y
              prender o apagar la wea.
            • Fila 3: cuándo parte, po perkin.
            • Fila 4: cuánto dura el webeo.
            • Fila 5: los anotaos y sus premios.
            • TNT: a la chucha el evento (Shift + clic).

            No se prende solo, po aweonao: lo tení que
            prender y apagar voh."""),

    /** Facciones (admin). */
    ADMIN_FACTION_LIST("¿Qué puedes hacer aquí?", """
            • Ver todas las facciones, con su dueño y
              cuántos integrantes tienen.
            • Hacer clic en una: editarla, aunque no
              seas el dueño.""",
            "Los piños del server, jefe", """
            • Sapea toos los piños, quién manda y
              cuántos culiaos son.
            • Hácele clic a uno y métete no más, si
              pa eso soi el que manda, po weón."""),

    /** Editar facción. */
    ADMIN_FACTION("¿Cómo edito la facción?", """
            • Estandarte de arriba: haz clic con otro en
              la mano para cambiarlo.
            • Cambiar el nombre y la descripción.
            • Brújula: clic para fijar la ubicación donde
              estás, Shift + clic para quitarla.
            • Perla: ir a la ubicación.
            • Cabezas: Shift + clic para expulsar.
            • TNT: disolver la facción (Shift + clic).""",
            "Métele mano al piño, jefe", """
            • El trapo de arriba: agarra otro en la mano
              y hácele clic, po weón.
            • Cámbiale el nombre y la descripción.
            • Brújula: clic y la guarida quea donde
              estai parao. Shift + clic y la borrai.
            • Perla: te teletransportai a la guarida.
            • Cabezas: Shift + clic y echai al culiao.
            • TNT: el piño a la chucha (Shift + clic)."""),

    /** Jugadores (admin). */
    ADMIN_PLAYER_LIST("¿Qué puedes hacer aquí?", """
            • Ver a los jugadores conectados, con su
              raza y sus Favores del arquitecto.
            • Hacer clic en uno: editarlo.""",
            "Los giles conectaos, jefe", """
            • Sapea a los weones que andan en el server.
            • Hácele clic a uno y métele mano."""),

    /** Editar jugador. */
    ADMIN_PLAYER("¿Cómo edito al jugador?", """
            • Etiqueta: clic para escribir su raza,
              Shift + clic para quitarla.
            • Botones verdes y rojos: sumar o restar
              Favores del arquitecto.

            Solo los operadores pueden cambiar esto.""",
            "Tunea al culiao, po weón", """
            • Etiqueta: clic y le poní la raza.
              Shift + clic y se la borrai.
            • Los verdes dan favores, los rojos se los
              quitan por saco e wea.

            Esto lo hací voh no más, po jefe.""");

    private final String title;
    private final String text;
    private final String secretTitle;
    private final String secretText;

    Manual(String title, String text, String secretTitle, String secretText) {
        this.title = title;
        this.text = text;
        this.secretTitle = secretTitle;
        this.secretText = secretText;
    }

    /** El libro para este jugador, en la versión que le corresponde. */
    public ItemStack item(ServerPlayer player) {
        boolean secret = SecretMode.isActive(player);
        return MenuItems.glint(MenuItems.icon(Items.KNOWLEDGE_BOOK,
                secret ? secretTitle : title,
                secret ? ChatFormatting.RED : ChatFormatting.AQUA,
                (secret ? secretText : text).lines().toList()));
    }
}
