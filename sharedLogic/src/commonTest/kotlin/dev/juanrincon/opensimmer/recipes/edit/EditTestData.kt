package dev.juanrincon.opensimmer.recipes.edit

/**
 * A recipe as `GET /api/recipes/{slug}` sends it, with fields the app does not model (extras,
 * substitutions, note references) that a save must send back untouched.
 */
internal val EDIT_SERVER_RECIPE = """
{
  "id": "recipe-1", "userId": "user-1", "householdId": "h-1", "groupId": "g-1",
  "name": "Sheet Pan Chicken", "slug": "sheet-pan-chicken", "image": "abc",
  "recipeServings": 4.0, "recipeYieldQuantity": 0.0, "recipeYield": "",
  "totalTime": null, "prepTime": "10 minutes", "performTime": "30 minutes",
  "totalTimeSeconds": null, "prepTimeSeconds": 600, "performTimeSeconds": 1800,
  "description": "Easy.",
  "recipeCategory": [{"id": "cat-1", "groupId": "g-1", "name": "Dinner", "slug": "dinner"}],
  "tags": [{"id": "tag-1", "groupId": "g-1", "name": "Chicken", "slug": "chicken"}],
  "tools": [],
  "rating": null, "orgURL": "https://example.com",
  "dateAdded": "2026-01-01", "dateUpdated": "2026-12-20T10:00:00Z",
  "createdAt": "2026-01-01T00:00:00Z", "updatedAt": "2026-12-20T10:00:00Z", "lastMade": null,
  "recipeIngredient": [
    {"quantity": 0.75, "unit": null,
     "food": {"id": "food-1", "name": "Black pepper", "pluralName": null, "description": "", "labelId": null, "label": null, "createdAt": "2026-01-01T00:00:00Z", "updatedAt": "2026-01-01T00:00:00Z", "extras": {"k": "v"}},
     "note": "freshly ground", "display": "¾ black pepper", "title": "Chicken", "originalText": null,
     "referenceId": "ref-1", "substitutions": [{"substituteFoodId": "food-2", "note": "ground", "substituteFood": {"id": "food-2", "name": "White pepper", "pluralName": null}}], "referencedRecipe": null},
    {"quantity": 0.0, "unit": null, "food": null, "note": "3 cups cooked rice", "display": "3 cups cooked rice",
     "title": null, "originalText": "3 cups cooked rice", "referenceId": "ref-2", "substitutions": []}
  ],
  "recipeInstructions": [
    {"id": "step-1", "title": "", "summary": "", "text": "Bake 30 minutes.",
     "ingredientReferences": [{"referenceId": "ref-1"}], "noteReferences": [{"referenceId": "note-ref"}],
     "durationSeconds": 1800}
  ],
  "nutrition": {"calories": "412", "carbohydrateContent": null, "cholesterolContent": null, "fatContent": null,
    "fiberContent": null, "proteinContent": null, "saturatedFatContent": null, "sodiumContent": null,
    "sugarContent": null, "transFatContent": null, "unsaturatedFatContent": null},
  "settings": {"public": true, "showNutrition": false, "showAssets": false, "landscapeView": false, "disableComments": false, "locked": false},
  "assets": [], "notes": [{"title": "Make ahead", "text": "Keeps.", "referenceId": "note-ref"}],
  "extras": {"source": "imported"}, "comments": []
}
""".trimIndent()
