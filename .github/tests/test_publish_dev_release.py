"""Exercise release notes and retries/promotion without contacting GitHub."""

import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "scripts" / "publish-dev-release.sh"


class PublishDevReleaseTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.git("init", "--quiet")
        self.git("config", "user.name", "Release tests")
        self.git("config", "user.email", "releases@example.com")
        self.git("commit", "--quiet", "--allow-empty", "--no-gpg-sign", "-m", "Initial commit")
        self.git("tag", "dev-142")
        self.git(
            "commit", "--quiet", "--allow-empty", "--no-gpg-sign",
            "-m", "Fix \"quoted\" names & $(do-not-run) `commands`\n\nDetailed commit body.",
        )
        self.git("commit", "--quiet", "--allow-empty", "--no-gpg-sign", "-m", "Add Unicode ↓ support")
        self.sha = self.git("rev-parse", "HEAD")
        self.apk = self.root / "app-debug.apk"
        self.apk.write_bytes(b"test APK")
        self.calls_file = self.root / "calls.jsonl"
        gh = self.root / "gh"
        gh.write_text(
            "#!/usr/bin/env python3\n"
            "import json, os, sys\n"
            "args = sys.argv[1:]\n"
            "with open(os.environ['GH_CALLS'], 'a') as log:\n"
            "    log.write(json.dumps(args) + '\\n')\n"
            "if args[1] == os.environ.get('GH_FAIL_COMMAND'):\n"
            "    sys.exit(1)\n"
            "if args[:2] == ['release', 'view']:\n"
            "    release = os.environ['GH_VIEW_RESULT']\n"
            "    if release == 'null':\n"
            "        sys.exit(1)\n"
            "    print(release)\n"
            "elif args[:2] == ['release', 'list']:\n"
            "    print(os.environ['GH_PREVIOUS_TAG'])\n"
        )
        gh.chmod(0o755)

    def git(self, *args):
        return subprocess.run(
            ["git", *args], cwd=self.root, check=True, capture_output=True, text=True,
        ).stdout.strip()

    def run_publisher(self, release=None, fail_command="", previous_tag="dev-142"):
        env = os.environ.copy()
        env.update(
            PATH=f"{self.root}{os.pathsep}{env['PATH']}",
            GITHUB_RUN_NUMBER="143",
            GITHUB_SHA=self.sha,
            GH_CALLS=str(self.calls_file),
            GH_VIEW_RESULT=json.dumps(release),
            GH_FAIL_COMMAND=fail_command,
            GH_PREVIOUS_TAG=previous_tag,
        )
        result = subprocess.run(
            ["bash", str(SCRIPT), str(self.apk)],
            env=env,
            cwd=self.root,
            capture_output=True,
            text=True,
        )
        calls = (
            [json.loads(line) for line in self.calls_file.read_text().splitlines()]
            if self.calls_file.exists()
            else []
        )
        return result, calls

    def release(self, *, draft=False, prerelease=True, sha=None, assets=True):
        return {
            "isDraft": draft,
            "isPrerelease": prerelease,
            "targetCommitish": self.sha if sha is None else sha,
            "assets": [{"name": "app-debug.apk", "size": 123}] if assets else [],
        }

    def test_new_release_is_uploaded_as_draft_before_publishing(self):
        result, calls = self.run_publisher()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual([call[1] for call in calls], ["view", "list", "create", "upload", "edit"])
        self.assertTrue(all(call[2] == "dev-143" for call in calls if call[1] != "list"))
        self.assertIn("--exclude-drafts", calls[1])
        self.assertNotIn("--exclude-pre-releases", calls[1])
        self.assertIn("--draft", calls[2])
        self.assertIn("--prerelease", calls[2])
        self.assertEqual(calls[2][calls[2].index("--target") + 1], self.sha)
        self.assertEqual(calls[3][3], str(self.apk))
        self.assertIn("--draft=false", calls[4])
        self.assertIn("--prerelease", calls[4])
        self.assertIn("--latest=false", calls[4])

    def test_notes_list_commit_subjects_since_previous_release(self):
        result, calls = self.run_publisher()
        self.assertEqual(result.returncode, 0, result.stderr)
        create = calls[2]
        self.assertEqual(
            create[create.index("--notes") + 1],
            "Android version code: 143.\n\n## Commits\n\n"
            "- Add Unicode ↓ support\n"
            '- Fix "quoted" names & $(do-not-run) `commands`',
        )

    def test_first_release_lists_full_history(self):
        result, calls = self.run_publisher(previous_tag="")
        self.assertEqual(result.returncode, 0, result.stderr)
        create = calls[2]
        notes = create[create.index("--notes") + 1]
        self.assertEqual(len([line for line in notes.splitlines() if line.startswith("- ")]), 3)
        self.assertTrue(notes.endswith("- Initial commit"))

    def test_build_of_same_commit_has_no_new_commits(self):
        self.git("tag", "--force", "dev-142")
        result, calls = self.run_publisher()
        self.assertEqual(result.returncode, 0, result.stderr)
        create = calls[2]
        self.assertEqual(
            create[create.index("--notes") + 1],
            "Android version code: 143.\n\n## Commits\n\n",
        )

    def test_notes_do_not_include_commits_after_build_sha(self):
        self.git("commit", "--quiet", "--allow-empty", "--no-gpg-sign", "-m", "Future commit")
        result, calls = self.run_publisher()
        self.assertEqual(result.returncode, 0, result.stderr)
        create = calls[2]
        self.assertNotIn("Future commit", create[create.index("--notes") + 1])

    def test_failed_release_lookup_does_not_create_release(self):
        result, calls = self.run_publisher(fail_command="list")
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual([call[1] for call in calls], ["view", "list"])

    def test_missing_previous_tag_does_not_create_release(self):
        result, calls = self.run_publisher(previous_tag="missing-tag")
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual([call[1] for call in calls], ["view", "list"])

    def test_retry_resumes_unpublished_draft(self):
        result, calls = self.run_publisher(self.release(draft=True, assets=False))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual([call[1] for call in calls], ["view", "upload", "edit"])
        self.assertIn("--clobber", calls[1])

    def test_published_prerelease_and_promoted_release_are_unchanged(self):
        for prerelease in (True, False):
            with self.subTest(prerelease=prerelease):
                self.calls_file.unlink(missing_ok=True)
                result, calls = self.run_publisher(self.release(prerelease=prerelease))
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual([call[1] for call in calls], ["view"])

    def test_commit_collision_is_rejected(self):
        for draft in (True, False):
            with self.subTest(draft=draft):
                self.calls_file.unlink(missing_ok=True)
                result, calls = self.run_publisher(self.release(draft=draft, sha="b" * 40))
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("different commit", result.stdout)
                self.assertEqual([call[1] for call in calls], ["view"])

    def test_incomplete_published_release_is_not_modified(self):
        for assets in ([], [{"name": "app-debug.apk", "size": 0}]):
            with self.subTest(assets=assets):
                self.calls_file.unlink(missing_ok=True)
                release = self.release()
                release["assets"] = assets
                result, calls = self.run_publisher(release)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("missing its APK", result.stdout)
                self.assertEqual([call[1] for call in calls], ["view"])

    def test_failed_creation_does_not_upload(self):
        result, calls = self.run_publisher(fail_command="create")
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual([call[1] for call in calls], ["view", "list", "create"])

    def test_failed_upload_does_not_publish(self):
        result, calls = self.run_publisher(fail_command="upload")
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual([call[1] for call in calls], ["view", "list", "create", "upload"])

    def test_empty_apk_is_rejected_without_contacting_github(self):
        self.apk.write_bytes(b"")
        result, calls = self.run_publisher()
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(calls, [])


if __name__ == "__main__":
    unittest.main()
