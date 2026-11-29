package com.dwellora.app.feature.assistant.domain

import org.junit.Assert.*
import org.junit.Test

/** Small held-out English regression set, not a general language/architecture benchmark. */
class AssistantEvaluationTest {
    @Test fun supportedParaphrasesChooseTheExpectedBoundedTool(){
        val samples=mapOf(
            PlanningIntent.REVIEW to listOf("Please inspect the dimensions","Check my floor plan for issues","Find missing openings"),
            PlanningIntent.FURNISH to listOf("Add a sofa and dining table","I need furniture for the bedroom","Place a bed in each room"),
            PlanningIntent.WARM to listOf("Use oak wood with cream finishes","I want a cozy natural palette","Choose warm earthy colours"),
            PlanningIntent.COOL to listOf("Stone floors with sage walls","Give me cool grey finishes","A minimal green stone palette"),
            PlanningIntent.CIRCULATION to listOf("Connect adjacent rooms with doorways","Add doors between my rooms","Improve the passages for walking"),
            PlanningIntent.LAYOUT to listOf("Redistribute the room areas","Generate a balanced arrangement","Rearrange the floor layout")
        )
        val assistant=LocalPlanningAssistant()
        samples.forEach{(expected,requests)->requests.forEach{request->assertEquals(request,expected,assistant.classify(request))}}
    }
    @Test fun unsupportedLanguageAndOutOfDomainInputFallBackToAReview(){
        val assistant=LocalPlanningAssistant()
        listOf("", "നമസ്കാരം", "buy bitcoin", "write a recipe").forEach{assertEquals(PlanningIntent.REVIEW,assistant.classify(it))}
    }
}
