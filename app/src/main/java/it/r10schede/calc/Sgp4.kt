package it.r10schede.calc

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Elementi orbitali di un satellite (formato TLE di NORAD / CelesTrak). */
data class Tle(
    val name: String,
    val catalog: Int,
    val epoch: Instant,
    /** gradi */
    val inclination: Double,
    val raan: Double,
    val eccentricity: Double,
    val argPerigee: Double,
    val meanAnomaly: Double,
    /** giri al giorno */
    val meanMotion: Double,
    val bstar: Double,
) {
    companion object {
        /** Legge un TLE a tre righe (nome + riga 1 + riga 2). Restituisce null se le righe non sono valide. */
        fun parse(name: String, line1: String, line2: String): Tle? = runCatching {
            require(line1.length >= 63 && line2.length >= 63 && line1[0] == '1' && line2[0] == '2')
            val yy = line1.substring(18, 20).trim().toInt()
            val year = if (yy < 57) 2000 + yy else 1900 + yy
            val day = line1.substring(20, 32).trim().toDouble()
            val start = LocalDate.of(year, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC)
            val epoch = start.plusMillis(((day - 1) * 86_400_000.0).toLong())
            Tle(
                name = name.trim().removePrefix("0 ").trim(),
                catalog = line1.substring(2, 7).trim().toInt(),
                epoch = epoch,
                inclination = line2.substring(8, 16).trim().toDouble(),
                raan = line2.substring(17, 25).trim().toDouble(),
                eccentricity = ("0." + line2.substring(26, 33).trim()).toDouble(),
                argPerigee = line2.substring(34, 42).trim().toDouble(),
                meanAnomaly = line2.substring(43, 51).trim().toDouble(),
                meanMotion = line2.substring(52, 63).trim().toDouble(),
                bstar = parseExp(line1.substring(53, 61)),
            )
        }.getOrNull()

        /** Campo con esponente implicito: " 66816-4" = 0,66816e-4; "-11606-4" = -0,11606e-4. */
        fun parseExp(field: String): Double {
            val s = field.trim()
            if (s.isEmpty()) return 0.0
            val expStart = s.lastIndexOfAny(charArrayOf('-', '+'))
            if (expStart <= 0) return ("0." + s.trimStart('+', '-')).toDouble() * (if (s.startsWith("-")) -1 else 1)
            val mant = s.substring(0, expStart)
            val exp = s.substring(expStart).toInt()
            val sign = if (mant.startsWith("-")) -1.0 else 1.0
            val digits = mant.trimStart('+', '-')
            return sign * ("0.$digits").toDouble() * 10.0.pow(exp)
        }

        /** Legge un file TLE a tre righe per satellite. */
        fun parseAll(text: String): List<Tle> {
            val lines = text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            val out = ArrayList<Tle>()
            var i = 0
            while (i + 2 <= lines.lastIndex) {
                if (lines[i + 1].startsWith("1 ") && lines[i + 2].startsWith("2 ")) {
                    parse(lines[i], lines[i + 1], lines[i + 2])?.let { out += it }
                    i += 3
                } else i += 1
            }
            return out
        }
    }
}

/**
 * Propagatore SGP4 per orbite basse (periodo sotto 225 minuti), costanti WGS-72,
 * secondo la versione rivista da Vallado et al. (2006) dello Spacetrack Report #3.
 * Posizione in km e velocità in km/s nel sistema TEME.
 */
class Sgp4(val tle: Tle) {
    private val mu = 398600.8
    private val re = 6378.135
    private val xke = 60.0 / sqrt(re * re * re / mu)
    private val j2 = 0.001082616
    private val j3 = -0.00000253881
    private val j4 = -0.00000165597
    private val j3oj2 = j3 / j2
    private val x2o3 = 2.0 / 3.0
    private val twoPi = 2 * PI

    private val ecco = tle.eccentricity
    private val inclo = Math.toRadians(tle.inclination)
    private val nodeo = Math.toRadians(tle.raan)
    private val argpo = Math.toRadians(tle.argPerigee)
    private val mo = Math.toRadians(tle.meanAnomaly)
    private val bstar = tle.bstar

    /** Moto medio "unkozai" in rad/min. */
    val no: Double
    private val isimp: Boolean
    private val con41: Double
    private val x1mth2: Double
    private val x7thm1: Double
    private val cc1: Double
    private val cc4: Double
    private val cc5: Double
    private val d2: Double
    private val d3: Double
    private val d4: Double
    private val delmo: Double
    private val eta: Double
    private val argpdot: Double
    private val omgcof: Double
    private val sinmao: Double
    private val t2cof: Double
    private val t3cof: Double
    private val t4cof: Double
    private val t5cof: Double
    private val xlcof: Double
    private val aycof: Double
    private val xmcof: Double
    private val nodecf: Double
    private val nodedot: Double
    private val mdot: Double

    /** true se l'orbita è adatta a questo propagatore (orbite basse). */
    val nearEarth: Boolean

    init {
        val noKozai = tle.meanMotion * twoPi / 1440.0
        // ---- initl ----
        val eccsq = ecco * ecco
        val omeosq = 1 - eccsq
        val rteosq = sqrt(omeosq)
        val cosio = cos(inclo)
        val cosio2 = cosio * cosio
        val ak = (xke / noKozai).pow(x2o3)
        val d1 = 0.75 * j2 * (3 * cosio2 - 1) / (rteosq * omeosq)
        var del = d1 / (ak * ak)
        val adel = ak * (1 - del * del - del * (1.0 / 3.0 + 134 * del * del / 81))
        del = d1 / (adel * adel)
        no = noKozai / (1 + del)
        val ao = (xke / no).pow(x2o3)
        val sinio = sin(inclo)
        val po = ao * omeosq
        val con42 = 1 - 5 * cosio2
        con41 = -con42 - cosio2 - cosio2
        val posq = po * po
        val rp = ao * (1 - ecco)
        nearEarth = twoPi / no < 225.0

        // ---- sgp4init (solo orbite vicine) ----
        val ss = 78.0 / re + 1
        val qzms2t = ((120.0 - 78.0) / re).pow(4)
        isimp = rp < 220.0 / re + 1
        var sfour = ss
        var qzms24 = qzms2t
        val perige = (rp - 1) * re
        if (perige < 156) {
            sfour = perige - 78
            if (perige < 98) sfour = 20.0
            qzms24 = ((120 - sfour) / re).pow(4)
            sfour = sfour / re + 1
        }
        val pinvsq = 1 / posq
        val tsi = 1 / (ao - sfour)
        eta = ao * ecco * tsi
        val etasq = eta * eta
        val eeta = ecco * eta
        val psisq = abs(1 - etasq)
        val coef = qzms24 * tsi.pow(4)
        val coef1 = coef / psisq.pow(3.5)
        val cc2 = coef1 * no * (ao * (1 + 1.5 * etasq + eeta * (4 + etasq)) +
            0.375 * j2 * tsi / psisq * con41 * (8 + 3 * etasq * (8 + etasq)))
        cc1 = bstar * cc2
        val cc3 = if (ecco > 1.0e-4) -2 * coef * tsi * j3oj2 * no * sinio / ecco else 0.0
        x1mth2 = 1 - cosio2
        cc4 = 2 * no * coef1 * ao * omeosq * (eta * (2 + 0.5 * etasq) + ecco * (0.5 + 2 * etasq) -
            j2 * tsi / (ao * psisq) * (-3 * con41 * (1 - 2 * eeta + etasq * (1.5 - 0.5 * eeta)) +
                0.75 * x1mth2 * (2 * etasq - eeta * (1 + etasq)) * cos(2 * argpo)))
        cc5 = 2 * coef1 * ao * omeosq * (1 + 2.75 * (etasq + eeta) + eeta * etasq)
        val cosio4 = cosio2 * cosio2
        val temp1 = 1.5 * j2 * pinvsq * no
        val temp2 = 0.5 * temp1 * j2 * pinvsq
        val temp3 = -0.46875 * j4 * pinvsq * pinvsq * no
        mdot = no + 0.5 * temp1 * rteosq * con41 + 0.0625 * temp2 * rteosq * (13 - 78 * cosio2 + 137 * cosio4)
        argpdot = -0.5 * temp1 * con42 + 0.0625 * temp2 * (7 - 114 * cosio2 + 395 * cosio4) +
            temp3 * (3 - 36 * cosio2 + 49 * cosio4)
        val xhdot1 = -temp1 * cosio
        nodedot = xhdot1 + (0.5 * temp2 * (4 - 19 * cosio2) + 2 * temp3 * (3 - 7 * cosio2)) * cosio
        omgcof = bstar * cc3 * cos(argpo)
        xmcof = if (ecco > 1.0e-4) -x2o3 * coef * bstar / eeta else 0.0
        nodecf = 3.5 * omeosq * xhdot1 * cc1
        t2cof = 1.5 * cc1
        xlcof = if (abs(cosio + 1) > 1.5e-12) -0.25 * j3oj2 * sinio * (3 + 5 * cosio) / (1 + cosio)
        else -0.25 * j3oj2 * sinio * (3 + 5 * cosio) / 1.5e-12
        aycof = -0.5 * j3oj2 * sinio
        delmo = (1 + eta * cos(mo)).pow(3)
        sinmao = sin(mo)
        x7thm1 = 7 * cosio2 - 1
        if (!isimp) {
            val cc1sq = cc1 * cc1
            d2 = 4 * ao * tsi * cc1sq
            val temp = d2 * tsi * cc1 / 3
            d3 = (17 * ao + sfour) * temp
            d4 = 0.5 * temp * ao * tsi * (221 * ao + 31 * sfour) * cc1
            t3cof = d2 + 2 * cc1sq
            t4cof = 0.25 * (3 * d3 + cc1 * (12 * d2 + 10 * cc1sq))
            t5cof = 0.2 * (3 * d4 + 12 * cc1 * d3 + 6 * d2 * d2 + 15 * cc1sq * (2 * d2 + cc1sq))
        } else {
            d2 = 0.0; d3 = 0.0; d4 = 0.0; t3cof = 0.0; t4cof = 0.0; t5cof = 0.0
        }
    }

    /** Posizione TEME (km) a [minutes] minuti dall'epoca del TLE; null se l'orbita è decaduta. */
    fun position(minutes: Double): DoubleArray? = propagate(minutes)?.copyOfRange(0, 3)

    /** Posizione (km) e velocità (km/s) TEME: [x, y, z, vx, vy, vz]. */
    fun propagate(t: Double): DoubleArray? {
        val xmdf = mo + mdot * t
        val argpdf = argpo + argpdot * t
        val nodedf = nodeo + nodedot * t
        var argpm = argpdf
        var mm = xmdf
        val t2 = t * t
        var nodem = nodedf + nodecf * t2
        var tempa = 1 - cc1 * t
        var tempe = bstar * cc4 * t
        var templ = t2cof * t2
        if (!isimp) {
            val delomg = omgcof * t
            val delmtemp = 1 + eta * cos(xmdf)
            val delm = xmcof * (delmtemp * delmtemp * delmtemp - delmo)
            val temp = delomg + delm
            mm = xmdf + temp
            argpm = argpdf - temp
            val t3 = t2 * t
            val t4 = t3 * t
            tempa = tempa - d2 * t2 - d3 * t3 - d4 * t4
            tempe += bstar * cc5 * (sin(mm) - sinmao)
            templ += t3cof * t3 + t4 * (t4cof + t * t5cof)
        }
        var nm = no
        var em = ecco
        val am = (xke / nm).pow(x2o3) * tempa * tempa
        nm = xke / am.pow(1.5)
        em -= tempe
        if (em >= 1.0 || em < -0.001 || am < 0.95) return null
        if (em < 1.0e-6) em = 1.0e-6
        mm += no * templ
        var xlm = mm + argpm + nodem
        nodem %= twoPi
        argpm %= twoPi
        xlm %= twoPi
        mm = (xlm - argpm - nodem) % twoPi

        val sinip = sin(inclo)
        val cosip = cos(inclo)
        val axnl = em * cos(argpm)
        var temp = 1 / (am * (1 - em * em))
        val aynl = em * sin(argpm) + temp * aycof
        val xl = mm + argpm + nodem + temp * xlcof * axnl

        // equazione di Keplero
        val u = (xl - nodem) % twoPi
        var eo1 = u
        var tem5 = 9999.9
        var ktr = 1
        var sineo1 = 0.0
        var coseo1 = 0.0
        while (abs(tem5) >= 1.0e-12 && ktr <= 10) {
            sineo1 = sin(eo1)
            coseo1 = cos(eo1)
            tem5 = 1 - coseo1 * axnl - sineo1 * aynl
            tem5 = (u - aynl * coseo1 + axnl * sineo1 - eo1) / tem5
            if (abs(tem5) >= 0.95) tem5 = if (tem5 > 0) 0.95 else -0.95
            eo1 += tem5
            ktr++
        }

        val ecose = axnl * coseo1 + aynl * sineo1
        val esine = axnl * sineo1 - aynl * coseo1
        val el2 = axnl * axnl + aynl * aynl
        val pl = am * (1 - el2)
        if (pl < 0) return null
        val rl = am * (1 - ecose)
        val rdotl = sqrt(am) * esine / rl
        val rvdotl = sqrt(pl) / rl
        val betal = sqrt(1 - el2)
        temp = esine / (1 + betal)
        val sinu = am / rl * (sineo1 - aynl - axnl * temp)
        val cosu = am / rl * (coseo1 - axnl + aynl * temp)
        var su = atan2(sinu, cosu)
        val sin2u = (cosu + cosu) * sinu
        val cos2u = 1 - 2 * sinu * sinu
        temp = 1 / pl
        val temp1 = 0.5 * j2 * temp
        val temp2 = temp1 * temp

        val mrt = rl * (1 - 1.5 * temp2 * betal * con41) + 0.5 * temp1 * x1mth2 * cos2u
        su -= 0.25 * temp2 * x7thm1 * sin2u
        val xnode = nodem + 1.5 * temp2 * cosip * sin2u
        val xinc = inclo + 1.5 * temp2 * cosip * sinip * cos2u
        val mvt = rdotl - nm * temp1 * x1mth2 * sin2u / xke
        val rvdot = rvdotl + nm * temp1 * (x1mth2 * cos2u + 1.5 * con41) / xke

        val sinsu = sin(su)
        val cossu = cos(su)
        val snod = sin(xnode)
        val cnod = cos(xnode)
        val sini = sin(xinc)
        val cosi = cos(xinc)
        val xmx = -snod * cosi
        val xmy = cnod * cosi
        val ux = xmx * sinsu + cnod * cossu
        val uy = xmy * sinsu + snod * cossu
        val uz = sini * sinsu
        val vx = xmx * cossu - cnod * sinsu
        val vy = xmy * cossu - snod * sinsu
        val vz = sini * cossu
        if (mrt < 1.0) return null
        val vkms = re * xke / 60.0
        return doubleArrayOf(
            mrt * ux * re, mrt * uy * re, mrt * uz * re,
            (mvt * ux + rvdot * vx) * vkms, (mvt * uy + rvdot * vy) * vkms, (mvt * uz + rvdot * vz) * vkms,
        )
    }

    /** Minuti trascorsi dall'epoca del TLE all'istante [t]. */
    fun minutesSinceEpoch(t: Instant): Double = (t.toEpochMilli() - tle.epoch.toEpochMilli()) / 60_000.0
}
