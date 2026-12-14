package io.github.quezka.herald.presentation.entry

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import io.github.quezka.herald.application.HeraldServicesOwner
import io.github.quezka.herald.application.Intake
import io.github.quezka.herald.domain.CallRequest

/**
 * gemini link: android app functions (api 36+)
 * ksp generates `HeraldAppFunctionService` + `assets/herald_functions.xml`
 * kdoc = what gemini reads -> keep exact + short
 */
@RequiresApi(Build.VERSION_CODES.BAKLAVA)
@AppFunctionServiceEntryPoint(serviceName = "HeraldAppFunctionService", appFunctionXmlFileName = "herald_functions")
abstract class HeraldFunctions : AppFunctionService() {

    private val services get() = (application as HeraldServicesOwner).services

    /**
     * Phones one of the user's contacts with a normal phone call, and an AI voice assistant talks
     * for the user to deliver a message or reach a goal. The assistant says it is an AI.
     * Use it when the user asks to call someone and tell them something, e.g.
     * "call mum and tell her I'll be late". The user may have to confirm on the phone before it dials.
     *
     * @param contactName Name of the contact as saved in the address book, e.g. "Mamma" or "Luca Rossi".
     * @param message What the assistant should tell the person, or the goal of the call, in the user's words.
     * @return A short status: dialing, waiting for the user's confirmation, contact not found, or several matches.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun callContact(contactName: String, message: String): String {
        if (contactName.isBlank()) throw AppFunctionInvalidArgumentException("contactName is empty")
        return describe(services.submit(CallRequest(contactName, message), confirmed = false))
    }

    /**
     * Phones a phone number with a normal phone call, and an AI voice assistant talks for the user
     * to deliver a message or reach a goal. The assistant says it is an AI.
     * The user may have to confirm on the phone before it dials.
     *
     * @param number The phone number to call, with country code if known, e.g. "+39 333 1234567".
     * @param message What the assistant should tell the person, or the goal of the call, in the user's words.
     * @return A short status: dialing, or waiting for the user's confirmation.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun callNumber(number: String, message: String): String {
        if (number.count { it.isDigit() } < 3) throw AppFunctionInvalidArgumentException("not a phone number: $number")
        return describe(services.submit(CallRequest(number, message), confirmed = false))
    }

    private fun describe(i: Intake): String = when (i) {
        is Intake.Started -> "Calling ${i.call.target.name} now. A summary will arrive as a notification."
        is Intake.NeedsConfirm -> "Ready to call ${i.call.target.name} (${i.call.target.number}). Waiting for the user to confirm on the phone."
        is Intake.NeedsPick -> "Several contacts match: " + i.resolution.options.joinToString { "${it.name} ${it.label}".trim() } + ". Ask the user which one."
        is Intake.NotFound -> "No contact named \"${i.request.to}\" was found."
        Intake.Busy -> "Another AI call is already in progress."
    }
}
