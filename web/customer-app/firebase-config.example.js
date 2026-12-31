/**
 * Copy this file to `firebase-config.js` and replace placeholder values
 * with your Firebase Web App credentials from the Firebase Console.
 *
 * Never commit real API secrets or webhook keys to client code.
 */
window.NEXTGEN_CONFIG = {
  firebaseConfig: {
    apiKey: "YOUR_FIREBASE_WEB_API_KEY",
    authDomain: "gen-lang-client-0899815446.firebaseapp.com",
    projectId: "gen-lang-client-0899815446",
    storageBucket: "gen-lang-client-0899815446.firebasestorage.app",
    messagingSenderId: "YOUR_MESSAGING_SENDER_ID",
    appId: "YOUR_FIREBASE_WEB_APP_ID"
  },
  databaseId: "ai-studio-android-nextgens-5af2bbb9-fcf5-40a2-a935-228a86d83836",
  // Replace with your deployed Cloud Function HTTPS endpoint after running `firebase deploy --only functions`
  publicOrderEndpoint: "https://us-central1-gen-lang-client-0899815446.cloudfunctions.net/createPublicOrder",
  orderStatusEndpoint: ""
};
