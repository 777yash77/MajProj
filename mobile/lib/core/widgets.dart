import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../features/auth/auth_provider.dart';
import 'api/api_client.dart';
export 'api/api_client.dart' show formatInrPaise;

typedef Data = Map<String, dynamic>;
final resources =
    FutureProvider.autoDispose.family<dynamic, String>((ref, path) {
  ref.watch(authProvider.select((u) => u.valueOrNull?.userId));
  return ref.watch(apiClientProvider).get(path);
});
List<Data> rows(dynamic value) => (value as List).cast<Data>();
String localTime(dynamic iso) {
  final dt = DateTime.tryParse(iso?.toString() ?? '')
      ?.toUtc()
      .add(const Duration(minutes: 330));
  return dt == null
      ? '—'
      : '${dt.day}/${dt.month}/${dt.year} · ${dt.toIso8601String().substring(11, 16)} IST';
}

String tomorrow() => DateTime.now()
    .toUtc()
    .add(const Duration(days: 1, minutes: 330))
    .toIso8601String()
    .substring(0, 10);
String utc(String date, String time) =>
    DateTime.parse('${date}T$time:00+05:30').toUtc().toIso8601String();
int money(String input) {
  if (!RegExp(r'^\d{1,7}(\.\d{1,2})?$').hasMatch(input))
    throw const FormatException(
        'Enter a rupee amount with up to two decimals.');
  final parts = input.split('.');
  return int.parse(parts.first) * 100 +
      (parts.length == 1 ? 0 : int.parse(parts.last.padRight(2, '0')));
}

String errorText(Object e) => e is PlayGridApiException
    ? e.message
    : e is FormatException
        ? e.message
        : 'Could not complete this request. Please retry.';

class Panel extends StatelessWidget {
  final List<Widget> children;
  const Panel(this.children, {super.key});
  @override
  Widget build(BuildContext context) => Card(
      margin: const EdgeInsets.only(bottom: 14),
      elevation: 0,
      clipBehavior: Clip.hardEdge,
      child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              mainAxisSize: MainAxisSize.min,
              spacing: 12,
              children: children)));
}

class TitleText extends StatelessWidget {
  final String text;
  const TitleText(this.text, {super.key});
  @override
  Widget build(BuildContext context) => Text(text,
      style: Theme.of(context)
          .textTheme
          .titleLarge
          ?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -.6));
}

class Remote extends ConsumerWidget {
  final String path;
  final Widget Function(dynamic data) builder;
  const Remote(this.path, this.builder, {super.key});
  @override
  Widget build(BuildContext context, WidgetRef ref) =>
      ref.watch(resources(path)).when(
          data: builder,
          loading: () => const Padding(
              padding: EdgeInsets.all(16),
              child: LinearProgressIndicator(semanticsLabel: 'Loading')),
          error: (e, _) => Panel([
                Text(errorText(e)),
                OutlinedButton(
                    onPressed: () => ref.invalidate(resources(path)),
                    child: const Text('Retry'))
              ]));
}

class Feed extends ConsumerWidget {
  final String path;
  final Widget Function(Data item) item;
  final String empty;
  const Feed(this.path, this.item,
      {super.key, this.empty = 'Nothing here yet.'});
  @override
  Widget build(BuildContext context, WidgetRef ref) => Remote(path, (data) {
        final list = rows(data);
        return RefreshIndicator(
            onRefresh: () async {
              ref.invalidate(resources(path));
              await ref.read(resources(path).future);
            },
            child: ListView.builder(
                key: PageStorageKey(path),
                padding: const EdgeInsets.all(16),
                physics: const AlwaysScrollableScrollPhysics(),
                itemCount: list.isEmpty ? 1 : list.length,
                itemBuilder: (_, i) => list.isEmpty
                    ? Panel([
                        const Icon(Icons.calendar_today_outlined),
                        Text(empty)
                      ])
                    : item(list[i])));
      });
}

class ActionButton extends ConsumerStatefulWidget {
  final String title;
  final Future<String> Function(ApiClient api) run;
  final List<String> refresh;
  const ActionButton(this.title, this.run,
      {super.key, this.refresh = const []});
  @override
  ConsumerState<ActionButton> createState() => _ActionState();
}

class _ActionState extends ConsumerState<ActionButton> {
  bool busy = false;
  @override
  Widget build(BuildContext context) => FilledButton(
      onPressed: busy
          ? null
          : () async {
              setState(() => busy = true);
              String message;
              try {
                message = await widget.run(ref.read(apiClientProvider));
                if (!mounted) return;
                for (final path in widget.refresh) {
                  ref.invalidate(resources(path));
                }
              } catch (e) {
                message = errorText(e);
              }
              if (!mounted) return;
              setState(() => busy = false);
              ScaffoldMessenger.of(context)
                ..hideCurrentSnackBar()
                ..showSnackBar(SnackBar(content: Text(message)));
            },
      child: Text(busy ? 'Working…' : widget.title));
}

class Choice extends StatelessWidget {
  final String label;
  final Map<String, String> options;
  final String? value;
  final ValueChanged<String> change;
  const Choice(this.label, this.options, this.value, this.change, {super.key});
  @override
  Widget build(BuildContext context) => DropdownButtonFormField<String>(
      key: ValueKey(value),
      isExpanded: true,
      decoration: InputDecoration(labelText: label),
      initialValue: options.containsKey(value) ? value : null,
      items: options.entries
          .map((e) => DropdownMenuItem(
              value: e.key,
              child: Text(e.value, overflow: TextOverflow.ellipsis)))
          .toList(),
      onChanged: (v) {
        if (v != null) change(v);
      });
}

Map<String, String> names(dynamic list) =>
    {for (final v in rows(list)) v['id'] as String: v['name'] as String};

class Field extends StatelessWidget {
  final String label;
  final String? value;
  final ValueChanged<String> change;
  final bool numeric;
  const Field(this.label, this.value, this.change,
      {super.key, this.numeric = false});
  @override
  Widget build(BuildContext context) => TextFormField(
      initialValue: value,
      keyboardType: numeric
          ? const TextInputType.numberWithOptions(decimal: true)
          : TextInputType.text,
      decoration: InputDecoration(labelText: label),
      onChanged: change);
}
