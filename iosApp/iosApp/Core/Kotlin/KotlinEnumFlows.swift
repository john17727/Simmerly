import KotlinCoroutineSupport
import KotlinRuntime
import KotlinRuntimeSupport

// Swift export (Kotlin 2.5.0, Beta) can't read flows of Kotlin enums. The typed flow wrappers
// rebuild each element as a class wrapper and then cast it to the element type, which crashes
// for enums because they arrive as Swift enums, not classes. These read such a flow untyped and
// rebuild the enum from its Kotlin reference, the way the generated property getters do.
//
// Remove this file once KotlinTypedFlow handles enum elements itself.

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
