import KotlinCoroutineSupport
import KotlinRuntime
import KotlinRuntimeSupport
import Shared

// Swift export (Kotlin 2.5.0, Beta) can't bridge Kotlin enums inside generic containers. Flows
// and collections rebuild each element as a class wrapper and then cast it to the element type,
// which crashes for enums because they arrive as Swift enums, not classes.
//
// - Flows: read untyped here and the enum rebuilt from its Kotlin reference, the way the
//   generated property getters do.
// - Collections: sharedLogic's iosMain SwiftEnumCollections.kt hands over ordinals, and the
//   accessors at the bottom rebuild the enums. Read those instead of the Kotlin properties.
//
// Remove this file (and SwiftEnumCollections.kt) once Swift export bridges these itself.

/// Kotlin enums as Swift export generates them.
typealias KotlinEnum = _KotlinBridgeable & CaseIterable

private func kotlinEnum<E: KotlinEnum>(_ wrapper: KotlinBase) -> E {
    E(__externalRCRefUnsafe: wrapper.__externalRCRef(), options: .asBestFittingWrapper)
}

extension KotlinTypedStateFlow where Element: KotlinEnum {
    /// The current value; use this instead of `value`, which crashes for enum elements.
    var enumValue: Element {
        let untyped = _KotlinTypedStateFlowImpl<KotlinBase>.create(
            wrapped, KotlinBase.Type.self
        )
        return kotlinEnum(untyped.value)
    }
}

/// `observeFlow` for flows of Kotlin enums. Overload resolution picks it over the general one
/// for enum elements, so call sites don't change.
@MainActor
func observeFlow<Element: KotlinEnum>(
    _ flow: any KotlinTypedFlow<Element>,
    onEach: @escaping (Element) -> Void
) async {
    let untyped = _KotlinTypedFlowImpl<KotlinBase>.create(flow.wrapped, KotlinBase.Type.self)
    await observeFlow(untyped) { wrapper in onEach(kotlinEnum(wrapper)) }
}

// MARK: - Collections

private func kotlinEnums<E: RawRepresentable>(_ ordinals: [Int32]) -> [E] where E.RawValue == Int32 {
    ordinals.map { E(rawValue: $0)! }
}

extension ProfileSectionUi {
    /// `rows`, which crashes when read.
    var rowList: [ProfileRow] { kotlinEnums(rowOrdinals) }
}

extension EditProfileState {
    /// `permissions`, which crashes when read.
    var permissionList: [AccountPermission] { kotlinEnums(permissionOrdinals) }
}

extension RecipeDetailsState {
    /// `mobileTabs`, which crashes when read.
    var mobileTabList: [RecipeTab] { kotlinEnums(mobileTabOrdinals) }
}

extension TimelineState {
    /// `visibleTypes`, which crashes when read.
    var visibleTypeSet: Set<TimelineEventType> { Set(kotlinEnums(visibleTypeOrdinals)) }
}

extension ProviderEditor {
    /// `errors`, which crashes when read.
    var errorSet: Set<ProviderField> { Set(kotlinEnums(errorOrdinals)) }
}

extension AiSettings {
    /// `rolesOf(id)`, which crashes when read.
    func roles(of id: String) -> [AiRole] { kotlinEnums(roleOrdinalsOf(id: id)) }
}

extension Shared._ExportedKotlinPackages_dev_juanrincon_opensimmer_server_presentation_orbit_RestoreFlow_Running {
    /// `steps`, which crashes when read.
    var stepList: [RestoreStep] { kotlinEnums(stepOrdinals) }
}
