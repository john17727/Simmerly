package dev.juanrincon.simmerly.recipes.edit.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.raise.either
import dev.juanrincon.simmerly.core.data.remote.arrowNetworkHandler
import dev.juanrincon.simmerly.core.data.remote.arrowNetworkHandlerNoContent
import dev.juanrincon.simmerly.core.data.remote.dto.ItemListDto
import dev.juanrincon.simmerly.core.data.remote.executeTransport
import dev.juanrincon.simmerly.recipes.data.remote.dto.FoodDto
import dev.juanrincon.simmerly.recipes.data.remote.dto.SubstitutionDto
import dev.juanrincon.simmerly.recipes.data.remote.dto.UnitDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** What a recipe PUT can fail with, beyond the usual network errors. */
internal sealed interface PutRecipeError {
    data class Network(val error: DataError.NetworkError<Unit>) : PutRecipeError

    /** 403: the recipe is locked, or its household doesn't allow edits from other households. */
    data object Forbidden : PutRecipeError

    /** 4xx with the server's message, e.g. a validation error. */
    data class Rejected(val status: Int) : PutRecipeError
}

internal class RecipeEditNetworkClient(private val client: HttpClient) {

    /** The recipe exactly as the server has it. `{slug}` takes an id as well. */
    suspend fun getRecipeJson(idOrSlug: String): Either<DataError.NetworkError<Unit>, JsonObject> =
        arrowNetworkHandler { client.get("/api/recipes/$idOrSlug") }

    /** Replaces the whole recipe. Returns the saved recipe, whose slug may have changed. */
    suspend fun putRecipe(slug: String, body: JsonObject): Either<PutRecipeError, JsonObject> = either {
        val response = either<DataError.NetworkError<Unit>, _> {
            executeTransport { client.put("/api/recipes/$slug") { setBody(body) } }
        }.mapLeft { PutRecipeError.Network(it) }.bind()
        when (val status = response.status.value) {
            in 200..299 -> runCatching { response.body<JsonObject>() }
                .getOrElse { raise(PutRecipeError.Network(DataError.NetworkError.Serialization)) }
            403 -> raise(PutRecipeError.Forbidden)
            401 -> raise(PutRecipeError.Network(DataError.NetworkError.Unauthorized))
            in 500..599 -> raise(PutRecipeError.Network(DataError.NetworkError.ServerError))
            else -> raise(PutRecipeError.Rejected(status))
        }
    }

    /** A cheap request that only says whether the server answers. */
    suspend fun ping(): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.get("/api/app/about") }

    /** Uploads a new photo. [extension] has no dot, e.g. `jpg`. */
    suspend fun uploadImage(slug: String, bytes: ByteArray, extension: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.put("/api/recipes/$slug/image") {
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append("extension", extension)
                            append("image", bytes, Headers.build {
                                append(HttpHeaders.ContentType, "image/$extension")
                                append(HttpHeaders.ContentDisposition, "filename=\"recipe.$extension\"")
                            })
                        }
                    )
                )
            }
        }

    /** The server downloads the picture at [url], or the main photo of the page there. */
    suspend fun imageFromUrl(slug: String, url: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.post("/api/recipes/$slug/image") { setBody(ImageUrlDto(url)) }
        }

    suspend fun deleteImage(slug: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.delete("/api/recipes/$slug/image") }

    suspend fun createFood(name: String): Either<DataError.NetworkError<Unit>, FoodDto> =
        arrowNetworkHandler { client.post("/api/foods") { setBody(NameDto(name)) } }

    suspend fun createUnit(name: String): Either<DataError.NetworkError<Unit>, UnitDto> =
        arrowNetworkHandler { client.post("/api/units") { setBody(NameDto(name)) } }

    /** [path] is `categories`, `tags` or `tools`. */
    suspend fun createOrganizer(path: String, name: String): Either<DataError.NetworkError<Unit>, IdNameDto> =
        arrowNetworkHandler { client.post("/api/organizers/$path") { setBody(NameDto(name)) } }

    /** Foods matching [query], most used first is not available, so by name. */
    suspend fun searchFoods(query: String, perPage: Int): Either<DataError.NetworkError<Unit>, ItemListDto<FoodDto>> =
        arrowNetworkHandler {
            client.get("/api/foods") {
                if (query.isNotBlank()) parameter("search", query)
                parameter("orderBy", "name")
                parameter("orderDirection", "asc")
                parameter("page", 1)
                parameter("perPage", perPage)
            }
        }

    /** Every food, with how many recipes use it. */
    suspend fun getAllFoods(): Either<DataError.NetworkError<Unit>, ItemListDto<FoodDto>> = searchFoods("", perPage = -1)

    suspend fun getFood(id: String): Either<DataError.NetworkError<Unit>, FoodDto> =
        arrowNetworkHandler { client.get("/api/foods/$id") }

    /** The food exactly as the server has it, since [putFood] replaces all of it. */
    suspend fun getFoodJson(id: String): Either<DataError.NetworkError<Unit>, JsonObject> =
        arrowNetworkHandler { client.get("/api/foods/$id") }

    suspend fun putFood(id: String, body: JsonObject): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.put("/api/foods/$id") { setBody(body) } }

    /** Every unit; servers have a few dozen at most. */
    suspend fun getUnits(): Either<DataError.NetworkError<Unit>, ItemListDto<UnitDto>> =
        arrowNetworkHandler {
            client.get("/api/units") {
                parameter("orderBy", "name")
                parameter("orderDirection", "asc")
                parameter("page", 1)
                parameter("perPage", -1)
            }
        }

    /** [parser] is `nlp`, `brute` or `openai`. */
    suspend fun parseIngredients(
        lines: List<String>,
        parser: String,
    ): Either<DataError.NetworkError<Unit>, List<ParsedIngredientDto>> =
        arrowNetworkHandler {
            client.post("/api/parser/ingredients") {
                readingTimeout()
                setBody(ParseIngredientsDto(parser, lines))
            }
        }

    suspend fun parseIngredient(line: String, parser: String): Either<DataError.NetworkError<Unit>, ParsedIngredientDto> =
        arrowNetworkHandler {
            client.post("/api/parser/ingredient") {
                readingTimeout()
                setBody(ParseIngredientDto(parser, line))
            }
        }
}

/** An AI provider can take a while over a whole recipe, well past the client's usual limit. */
private fun HttpRequestBuilder.readingTimeout() = timeout {
    requestTimeoutMillis = READING_TIMEOUT_MILLIS
    socketTimeoutMillis = READING_TIMEOUT_MILLIS
}

private const val READING_TIMEOUT_MILLIS = 120_000L

@Serializable
internal data class NameDto(val name: String)

@Serializable
internal data class IdNameDto(val id: String, val name: String)

@Serializable
internal data class ImageUrlDto(val url: String)

@Serializable
internal data class ParseIngredientsDto(val parser: String, val ingredients: List<String>)

@Serializable
internal data class ParseIngredientDto(val parser: String, val ingredient: String)

@Serializable
internal data class ParsedIngredientDto(
    val input: String? = null,
    val confidence: ConfidenceDto = ConfidenceDto(),
    val ingredient: ParsedIngredientPartsDto,
)

@Serializable
internal data class ConfidenceDto(val average: Double? = null)

/** The parser's guess. A food or unit without an id is one the server doesn't have yet. */
@Serializable
internal data class ParsedIngredientPartsDto(
    val quantity: Double? = null,
    val unit: ParsedRefDto? = null,
    val food: ParsedRefDto? = null,
    val note: String? = null,
    /** A food here comes as an id alone, without its name. */
    val substitutions: List<SubstitutionDto> = emptyList(),
)

@Serializable
internal data class ParsedRefDto(
    val id: String? = null,
    val name: String,
    val pluralName: String? = null,
    val abbreviation: String? = null,
    val pluralAbbreviation: String? = null,
    val useAbbreviation: Boolean? = null,
)
