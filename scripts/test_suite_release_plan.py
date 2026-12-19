"""Read-only planner tests: python -m unittest discover -s scripts -p 'test_suite_*.py'."""

import copy
import io
import json
import subprocess
import tempfile
import unittest
from contextlib import redirect_stderr
from pathlib import Path
from unittest.mock import patch

import suite_release_plan as release
import suite_test_support as support

ROOT = Path(__file__).resolve().parents[1]
FIXTURE = ROOT / "megamek/testresources/suite-records/complete.json"

class FailureDetailTests(unittest.TestCase):
    def test_gradle_failure_survives_advice_footer_in_either_stream(self):
        output = (
            "FAILURE: Build failed with an exception.\n\n"
            "* What went wrong:\n"
            "Execution failed for task ':megamek:test'.\n"
            "> There were failing tests.\n\n"
            "* Try:\n"
            "> Run with --stacktrace option to get the stack trace.\n"
            "> Run with --info or --debug option to get more log output.\n"
            "> Run with --scan to get full insights.\n"
            "> Get more help at https://help.gradle.org.\n\n"
            "BUILD FAILED in 15s\n"
        )
        for stream in ("stdout", "stderr"):
            with self.subTest(stream=stream):
                error = subprocess.CalledProcessError(
                    1, ["gradlew", ":megamek:test"],
                    output=output if stream == "stdout" else "JVM warning\n",
                    stderr=output if stream == "stderr" else "JVM warning\n")
                detail = release.failure_detail(error)
                self.assertTrue(detail.startswith("exit 1: "))
                self.assertIn("Execution failed for task ':megamek:test'.", detail)
                self.assertIn("There were failing tests.", detail)
                self.assertNotIn("Run with", detail)
                self.assertNotIn("JVM warning", detail)

    def test_non_gradle_failure_retains_both_streams(self):
        error = subprocess.CalledProcessError(
            2, ["tool"], output=b"output cause\n", stderr=b"error cause\n")
        self.assertEqual(release.failure_detail(error),
                         "exit 2: error cause | output cause")

    def test_credentials_and_commands_are_not_exposed_in_either_stream(self):
        output = (
            "* What went wrong:\n"
            "Execution failed for task ':megamek:distTar'.\n"
            "Authorization: bearer credential-value\n"
            "password=credential-value\n"
            "cookie=credential-value\n"
            "download https://user:credential-value@example.invalid/file\n"
            + "opaque " + "a" * 40 + "\n"
            "* Try:\n"
            "token=credential-value\n"
        )
        error = subprocess.CalledProcessError(
            1, ["tool", "command-credential-value"],
            output=output.encode("utf-8"), stderr=output)
        detail = release.failure_detail(error)
        self.assertIn("Execution failed for task ':megamek:distTar'.", detail)
        self.assertIn("opaque [redacted]", detail)
        self.assertIn("download https://[redacted]@example.invalid/file", detail)
        self.assertNotIn("credential-value", detail)
        self.assertNotIn("a" * 40, detail)

    def test_urls_name_where_a_request_went_without_queries(self):
        output = (
            "* What went wrong:\n"
            "A problem occurred evaluating project ':megameklab'.\n"
            "> Could not find com.fasterxml.jackson.core:jackson-core:2.22.3.\n"
            "  Searched in the following locations:\n"
            "    - https://repo.maven.apache.org/maven2/com/fasterxml/jackson/core/"
            "jackson-core/2.22.3/jackson-core-2.22.3.pom\n"
            "* Try:\n"
        )
        gh = ("HTTP 502: Bad Gateway (https://api.github.com/repos/MegaMek/megamek/git/refs)\n"
              "redirected to https://objects.example.invalid/asset?X-Amz-Signature=signed-value\n")
        detail = release.failure_detail(subprocess.CalledProcessError(
            1, ["gradlew"], output=output, stderr=gh))
        self.assertIn("https://repo.maven.apache.org/maven2/com/fasterxml/jackson/core/"
                      "jackson-core/2.22.3/jackson-core-2.22.3.pom", detail)
        detail = release.failure_detail(subprocess.CalledProcessError(1, ["gh"], stderr=gh))
        self.assertIn("(https://api.github.com/repos/MegaMek/megamek/git/refs)", detail)
        self.assertIn("https://objects.example.invalid/asset?[redacted]", detail)
        self.assertNotIn("signed-value", detail)

    def test_long_gradle_sections_and_lines_are_bounded(self):
        output = "* What went wrong:\n" + "".join(
            f"cause {i}: " + "diagnostic text " * 40 + "\n" for i in range(100))
        output += "* Try:\n" + "footer\n" * 100
        error = subprocess.CalledProcessError(1, ["tool"], output=output, stderr=output)
        detail = release.failure_detail(error)
        self.assertLessEqual(len(detail), len("exit 1: ") + 20 * 200 + 19 * 3)
        self.assertIn("cause 0:", detail)
        self.assertIn("cause 18:", detail)
        self.assertNotIn("cause 19:", detail)
        self.assertNotIn("footer", detail)

    def test_missing_executable_remains_explicit(self):
        self.assertEqual(
            release.failure_detail(FileNotFoundError("private executable path")),
            "could not start executable (FileNotFoundError; check installation/PATH)")


class RetryTests(unittest.TestCase):
    def setUp(self):
        sleep = patch.object(release.time, "sleep")
        self.sleeps = sleep.start()
        self.addCleanup(sleep.stop)
        warnings = redirect_stderr(io.StringIO())
        self.warnings = warnings.__enter__()
        self.addCleanup(warnings.__exit__, None, None, None)

    @staticmethod
    def failed(stderr="", stdout=""):
        return subprocess.CalledProcessError(1, ["tool"], output=stdout, stderr=stderr)

    def test_gh_network_failures_server_errors_or_rate_limits_are_transient(self):
        for stderr in ("unexpected end of JSON input", "dial tcp: connection reset by peer",
                       'Post "https://api.github.com/graphql": EOF',
                       "error connecting to api.github.com\ncheck your internet connection",
                       "net/http: TLS handshake timeout",
                       "HTTP 502: Bad Gateway (https://api.github.com/x)", "HTTP 429",
                       "HTTP 403: You have exceeded a secondary rate limit"):
            with self.subTest(stderr=stderr):
                self.assertTrue(release.transient_gh_failure(self.failed(stderr.encode())))
        for stderr in ("HTTP 404: Not Found", "HTTP 422: Reference already exists",
                       "HTTP 403: Resource not accessible by integration",
                       "To get started with GitHub CLI, please run:  gh auth login",
                       "unknown flag: --methd", "invalid key: \"ref\"", ""):
            with self.subTest(stderr=stderr):
                self.assertFalse(release.transient_gh_failure(self.failed(stderr.encode())))
        self.assertFalse(release.transient_gh_failure(FileNotFoundError("gh")))

    def test_only_dependency_and_network_gradle_failures_are_transient(self):
        resolution = ("* What went wrong:\nA problem occurred evaluating project ':megameklab'.\n"
                      "> Could not resolve all files for configuration ':megameklab:runtime'.\n"
                      "   > Could not find com.fasterxml.jackson.core:jackson-core:2.22.3.\n"
                      "* Try:\n")
        wrapper = ("Exception in thread \"main\" java.net.SocketTimeoutException: Read timed out\n"
                   "\tat org.gradle.wrapper.Download.download(Download.java:1)\n")
        tests = ("ServerTest > connects() FAILED\n    java.net.SocketTimeoutException\n"
                 "* What went wrong:\nExecution failed for task ':megamek:test'.\n"
                 "> There were failing tests. See the report.\n* Try:\n")
        self.assertTrue(release.transient_gradle_failure(self.failed(stdout=resolution)))
        self.assertTrue(release.transient_gradle_failure(self.failed(stderr=wrapper)))
        self.assertFalse(release.transient_gradle_failure(self.failed(stdout=tests)))
        self.assertFalse(release.transient_gradle_failure(FileNotFoundError("gradlew")))

    def test_gh_get_repeats_a_transient_failure_and_warns(self):
        answers = [self.failed(b"unexpected end of JSON input"),
                   self.failed(b"HTTP 503: Service Unavailable"),
                   subprocess.CompletedProcess([], 0, stdout=b'{"ok": true}')]
        calls = []

        def runner(command, **kwargs):
            calls.append(command)
            answer = answers.pop(0)
            if isinstance(answer, Exception):
                raise answer
            return answer

        self.assertEqual(release.gh_get("repos/MegaMek/megamek/tags?per_page=100&page=1",
                                        runner=runner), {"ok": True})
        self.assertEqual(len(calls), 3)
        self.assertEqual([c.args[0] for c in self.sleeps.call_args_list],
                         list(release.RETRY_DELAYS))
        self.assertIn("::warning::gh API GET", self.warnings.getvalue())
        self.assertIn("attempt 2", self.warnings.getvalue())

    def test_gh_get_stops_after_three_attempts_or_a_permanent_failure(self):
        for stderr, attempts in ((b"HTTP 502: Bad Gateway", 3), (b"HTTP 404: Not Found", 1)):
            calls = []

            def runner(command, **kwargs):
                calls.append(command)
                raise self.failed(stderr)

            with self.subTest(stderr=stderr), self.assertRaisesRegex(
                    release.UnsafeInventory, "gh API GET .* failed: exit 1: HTTP"):
                release.gh_get("repos/MegaMek/megamek/tags?per_page=100&page=1", runner=runner)
            self.assertEqual(len(calls), attempts)

    def test_asset_download_repeats_and_keeps_only_the_complete_bytes(self):
        attempts = [(b"partial", b"HTTP 502: Bad Gateway", 1), (b"complete", b"", 0)]

        class Process:
            def __init__(self, command, stdout, stderr):
                data, diagnostics, self.code = attempts.pop(0)
                stderr.write(diagnostics)
                self.stdout = io.BytesIO(data)

            def __enter__(self):
                return self

            def __exit__(self, *exc):
                return False

            def wait(self):
                return self.code

        with tempfile.TemporaryDirectory() as temporary:
            destination = Path(temporary) / "asset"
            release.download_asset("megamek", 7, destination, popen=Process)
            self.assertEqual(destination.read_bytes(), b"complete")
        self.assertEqual(attempts, [])

    def test_run_gradle_repeats_with_fresh_dependency_resolution(self):
        calls = []

        def runner(command, **kwargs):
            calls.append(command)
            if len(calls) == 1:
                raise self.failed(stderr="* What went wrong:\n> Could not GET 'x'.\n* Try:\n")
            return subprocess.CompletedProcess(command, 0, stdout="")

        release.run_gradle(["gradlew", ":megamek:test"], "MegaMek :megamek:test", runner=runner)
        self.assertEqual(calls, [["gradlew", ":megamek:test"],
                                 ["gradlew", ":megamek:test", "--refresh-dependencies"]])


class VersionTests(unittest.TestCase):
    def test_line_and_branch_parsing(self):
        self.assertEqual(release.properties_line("major=0\nminor=51\npatch=2\n"), "0.51.02")
        self.assertEqual(release.properties_line("# c\nmajor = 0\nminor=51\npatch=01\n"),
                         "0.51.01")
        for text in ("major=0\nminor=51\n", "major=0\nminor=x\npatch=1\n"):
            with self.assertRaises(release.UnsafeInventory):
                release.properties_line(text)
        self.assertEqual(release.branch_line("releases/0.51.02"), "0.51.02")
        for name in ("main", "releases/0.51.2", "releases/0.51.02.1", "release/0.51.02",
                     "releases/0.51.02/x", None):
            self.assertIsNone(release.branch_line(name), name)

    def test_reserve_continues_the_line_counter_across_repositories(self):
        empty = {repo: [] for repo in release.REPOS.values()}
        self.assertEqual(release.reserve(empty, empty, "0.51.02"), "0.51.02.1")
        tags = dict(empty, megamek=["v0.51.02.31", "v0.51.03.9", "v0.51.01.40", "nightly"])
        releases = dict(empty, mekhq=["v0.51.02.32"], megameklab=["v0.51.2.33"])
        self.assertEqual(release.reserve(tags, releases, "0.51.02"), "0.51.02.34")
        self.assertEqual(release.reserve(tags, releases, "0.51.03"), "0.51.03.10")
        with self.assertRaises(release.UnsafeInventory):
            release.reserve(tags, releases, "0.51.2")
        with self.assertRaises(release.UnsafeInventory):
            release.reserve({"megamek": []}, releases, "0.51.02")

    def test_canonical_versions(self):
        self.assertTrue(release.canonical("0.51.02.7"))
        for value in ("0.51.2.7", "0.51.02.07", "0.51.02.0"):
            self.assertFalse(release.canonical(value) if release.VERSION.fullmatch(value)
                             else False, value)


class RecordTests(unittest.TestCase):
    def setUp(self):
        self.record = json.loads(FIXTURE.read_text(encoding="utf-8"))

    def test_fixture_and_both_channels(self):
        release.validate_record(self.record)
        self.record["channel"] = "experimental"
        release.validate_record(self.record)

    def test_rejects_old_schema_and_mixed_versions(self):
        changes = [
            lambda r: r.update(schemaVersion=1),
            lambda r: r.update(channel="weekly"),
            lambda r: r.pop("channel"),
            lambda r: r.update(membership="milestone"),
            lambda r: r.update(version="0.51.02", tag="v0.51.02"),
            lambda r: r["products"]["MekHQ"].update(version="0.51.02.6"),
            lambda r: r["products"]["MekHQ"].update(tag="v0.51.02.6"),
            lambda r: r["products"]["MegaMek"]["asset"].update(name="MegaMek-0.51.02.6.tar.gz"),
            lambda r: r["mmData"].update(commit="main"),
        ]
        for index, change in enumerate(changes):
            record = copy.deepcopy(self.record)
            change(record)
            with self.subTest(index=index), self.assertRaises(release.UnsafeInventory):
                release.validate_record(record)


def inventory(channel="experimental", branch="main", line="0.51.02", previous=None,
              rehearsal=False, commits=None, tags=None):
    empty = {repo: [] for repo in release.REPOS.values()}
    return {"channel": channel, "branch": branch, "rehearsal": rehearsal, "line": line,
            "commits": dict(commits or support.SHA), "tags": tags or empty,
            "releases": copy.deepcopy(empty), "previous": previous}


class PlanTests(unittest.TestCase):
    def test_first_experimental(self):
        proposal = release.plan(inventory())
        self.assertEqual(proposal["versionCandidate"], "0.51.02.1")
        self.assertIsNone(proposal["previousTag"])
        self.assertFalse(proposal["noop"])

    def test_noop_only_when_every_source_is_unchanged(self):
        fake = support.FakeGitHub()
        previous = fake.add_suite("experimental", "0.51.02.4", support.SHA)
        tags = {repo: list(fake.tags[repo]) for repo in release.REPOS.values()}
        proposal = release.plan(inventory(previous=previous, tags=tags))
        self.assertTrue(proposal["noop"])
        self.assertEqual(proposal["versionCandidate"], "0.51.02.5")
        self.assertEqual(proposal["previousTag"], "v0.51.02.4")
        for repo in release.SOURCES:
            commits = dict(support.SHA, **{repo: "f" * 40})
            self.assertFalse(release.plan(inventory(previous=previous, tags=tags,
                                                    commits=commits))["noop"], repo)

    def test_channel_and_branch_rules(self):
        for bad in (inventory(branch="releases/0.51.02"),
                    inventory(rehearsal=True),
                    inventory("core", "main"),
                    inventory("core", "releases/0.51.01"),
                    inventory("core", "releases/0.51.02", rehearsal=True),
                    inventory("stable"),
                    inventory(line="0.51.2"),
                    dict(inventory(), surprise=True)):
            with self.subTest(bad=bad), self.assertRaises(release.UnsafeInventory):
                release.plan(bad)
        self.assertEqual(release.plan(inventory("core", "releases/0.51.02"))["channel"], "core")
        self.assertTrue(release.plan(inventory("core", "main", rehearsal=True))["rehearsal"])

    def test_previous_must_match_channel_and_versions_increase(self):
        fake = support.FakeGitHub()
        core = fake.add_suite("core", "0.51.02.9", support.SHA)
        with self.assertRaisesRegex(release.UnsafeInventory, "another channel"):
            release.plan(inventory(previous=core))
        # A Core line older than the previous Core release cannot be published again.
        with self.assertRaisesRegex(release.UnsafeInventory, "not newer"):
            release.plan(inventory("core", "releases/0.51.01", line="0.51.01", previous=core))


class GetTests(unittest.TestCase):
    def test_whitelist(self):
        allowed = [
            "repos/MegaMek/megamek/git/ref/heads/main",
            "repos/MegaMek/mm-data/git/ref/heads/releases/0.51.02",
            "repos/MegaMek/mekhq/git/matching-refs/heads/releases/?per_page=100",
            "repos/MegaMek/megamek/contents/megamek/resources/Version.properties?ref=" + "a" * 40,
            "repos/MegaMek/megameklab/commits/v0.51.02.3",
            "repos/MegaMek/megamek/commits/" + "a" * 40,
            "repos/MegaMek/mekhq/git/ref/tags/v0.51.02.3",
            "repos/MegaMek/megamek/tags?per_page=100&page=2",
            "repos/MegaMek/megamek/releases?per_page=100&page=1",
        ]
        denied = [
            "repos/MegaMek/megamek/git/ref/heads/feature",
            "repos/MegaMek/megamek/git/ref/heads/releases/0.51.2",
            "repos/MegaMek/mekhq/contents/megamek/resources/Version.properties?ref=" + "a" * 40,
            "repos/MegaMek/megamek/contents/megamek/resources/Version.properties?ref=main",
            "repos/MegaMek/mm-data/releases?per_page=100&page=1",
            "repos/MegaMek/other/git/ref/heads/main",
            "repos/Other/megamek/git/ref/heads/main",
            "repos/MegaMek/megamek/commits/v0.51.2.3",
            "repos/MegaMek/mekhq/commits/" + "a" * 40,
            "repos/MegaMek/megamek/commits/" + "A" * 40,
            "repos/MegaMek/megamek/releases/generate-notes",
        ]
        ok = lambda command, **kwargs: subprocess.CompletedProcess(command, 0, stdout=b"{}")
        for endpoint in allowed:
            self.assertEqual(release.gh_get(endpoint, runner=ok), {}, endpoint)
        for endpoint in denied:
            with self.subTest(endpoint=endpoint), self.assertRaises(release.UnsafeInventory):
                release.gh_get(endpoint, runner=ok)


class DiscoveryTests(unittest.TestCase):
    def setUp(self):
        self.fake = support.FakeGitHub(line="0.51.02")

    def discover(self, channel, branch=None, rehearsal=False):
        return release.discovered_inventory(channel, branch, rehearsal,
                                            getter=self.fake.get, fetch=self.fake.fetch)

    def test_experimental_builds_main_after_previous_experimental(self):
        old = dict(support.SHA, megamek="e" * 40)
        self.fake.add_suite("experimental", "0.51.02.3", old)
        self.fake.add_suite("core", "0.51.01.20", old)
        found = self.discover("experimental")
        self.assertEqual(found["branch"], "main")
        self.assertEqual(found["previous"]["version"], "0.51.02.3")
        proposal = release.plan(found)
        self.assertEqual(proposal["versionCandidate"], "0.51.02.4")
        self.assertFalse(proposal["noop"])

    def test_experimental_refuses_a_line_that_was_already_cut(self):
        self.fake.set_branch("releases/0.51.02", support.SHA)
        with self.assertRaisesRegex(release.UnsafeInventory, "bump Version.properties"):
            self.discover("experimental")

    def restamp(self, text, branch="main"):
        return self.fake.version_file(text, None, "stamp", branch=branch)

    def test_a_revision_stamp_on_the_released_commit_is_not_a_change(self):
        self.fake.add_suite("experimental", "0.51.02.3", support.SHA)
        stamped = self.restamp(support.properties("0.51.02") + "revision=3\n")
        found = self.discover("experimental")
        self.assertEqual(found["commits"], support.SHA)
        self.assertTrue(release.plan(found)["noop"])
        # Anything else in the stamp commit, or any commit after it, is a real change.
        self.restamp(support.properties("0.51.02") + "revision=3\nnotes=hi\n")
        self.assertFalse(release.plan(self.discover("experimental"))["noop"])
        self.fake.heads[("megamek", "main")] = stamped
        self.fake.commits[stamped]["files"].append({"filename": "readme.md"})
        self.assertFalse(release.plan(self.discover("experimental"))["noop"])

    def test_a_revision_stamp_after_other_changes_is_built_as_is(self):
        self.fake.add_suite("experimental", "0.51.02.3", dict(support.SHA, megamek="e" * 40))
        stamped = self.restamp(support.properties("0.51.02") + "revision=3\n")
        found = self.discover("experimental")
        self.assertEqual(found["commits"]["megamek"], stamped)
        self.assertEqual(release.plan(found)["versionCandidate"], "0.51.02.4")

    def test_revision_helpers(self):
        self.assertEqual(release.properties_revision("patch=01\n#revision=1\n"), 0)
        self.assertEqual(release.properties_revision("patch=01\nrevision=\n"), 0)
        self.assertEqual(release.properties_revision("patch=01\r\n revision = 12 \r\n"), 12)
        for text in ("revision=1\nrevision=2\n", "revision=x\n", "revision=-1\n"):
            with self.subTest(text=text), self.assertRaises(release.UnsafeInventory):
                release.properties_revision(text)
        self.assertEqual(release.without_revision("a=1\n#revision=1\nb=2\n"),
                         release.without_revision("a=1\nrevision=7\nb=2\n"))
        self.assertNotEqual(release.without_revision("a=1\n# revision notes\n"),
                            release.without_revision("a=1\n"))

    def test_core_uses_the_newest_release_branch_and_continues_its_counter(self):
        with self.assertRaisesRegex(release.UnsafeInventory, "Core cut first"):
            self.discover("core")
        self.fake.add_suite("experimental", "0.51.02.32", support.SHA)
        branch = {repo: support.sha("core" + repo) for repo in release.SOURCES}
        self.fake.set_branch("releases/0.51.01", support.SHA, "0.51.01")
        self.fake.set_branch("releases/0.51.02", branch, "0.51.02")
        self.fake.set_branch("main", dict(support.SHA, megamek="9" * 40), "0.51.03")
        found = self.discover("core")
        self.assertEqual(found["branch"], "releases/0.51.02")
        self.assertEqual(found["commits"], branch)
        self.assertIsNone(found["previous"])
        self.assertEqual(release.plan(found)["versionCandidate"], "0.51.02.33")

    def test_core_branch_must_exist_everywhere_and_match_its_line(self):
        self.fake.set_branch("releases/0.51.02", {"megamek": "a" * 40}, "0.51.02")
        with self.assertRaises(release.UnsafeInventory):
            self.discover("core")
        self.fake.set_branch("releases/0.51.02", support.SHA, "0.51.03")
        with self.assertRaisesRegex(release.UnsafeInventory, "own line"):
            self.discover("core")

    def test_rehearsal_builds_main_as_core(self):
        found = self.discover("core", rehearsal=True)
        self.assertEqual((found["branch"], found["channel"]), ("main", "core"))

    def test_records_are_found_per_channel_and_malformed_ones_block(self):
        self.fake.add_suite("core", "0.51.01.5", support.SHA)
        self.fake.add_suite("experimental", "0.51.02.1", support.SHA)
        records = release.complete_records(self.fake.releases["megamek"], self.fake.fetch)
        self.assertEqual([r["version"] for r in records], ["0.51.01.5", "0.51.02.1"])
        self.assertEqual(release.latest(records, "core")["version"], "0.51.01.5")
        self.assertIsNone(release.latest(records[:1], "experimental"))
        asset = self.fake.releases["megamek"][0]["assets"][-1]
        self.fake.assets[asset["id"]] = b"{}" + b" " * (asset["size"] - 2)
        with self.assertRaises(release.UnsafeInventory):
            release.complete_records(self.fake.releases["megamek"], self.fake.fetch)

    def test_drafts_are_left_out_of_the_inventory(self):
        # Only write tokens can list drafts, so they never take part in version allocation.
        before = release.plan(self.discover("experimental"))["versionCandidate"]
        self.fake.releases["mekhq"].append({"id": 5, "tag_name": "v0.51.02.7", "draft": True})
        inventory = self.discover("experimental")
        self.assertNotIn("v0.51.02.7", inventory["releases"]["mekhq"])
        self.assertEqual(before, release.plan(inventory)["versionCandidate"])
        self.fake.releases["mekhq"].append({"id": 6, "tag_name": "v0.51.02.8", "draft": "no"})
        with self.assertRaises(release.UnsafeInventory):
            self.discover("experimental")


if __name__ == "__main__":
    unittest.main()
